package com.example.desktop.sync

import com.example.data.GoogleLink
import com.example.data.TaskEntity
import com.example.desktop.data.DesktopRepository
import com.example.desktop.data.DesktopStore
import com.example.desktop.security.SecretStore
import com.example.googlesync.CalendarBook
import com.example.googlesync.CalendarRound
import com.example.googlesync.GoogleOAuth
import com.example.googlesync.GoogleScopes
import com.example.googlesync.GoogleTaskRound
import com.example.googlesync.GoogleTaskStore
import com.example.googlesync.GoogleTokens
import com.example.googlesync.Pkce
import com.example.googlesync.TaskSyncCommit
import com.example.googlesync.UrlConnectionGoogleHttp
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.awt.Desktop
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import kotlin.coroutines.coroutineContext

internal const val GOOGLE_TASK_SESSION = "google.tasks.session"

class DesktopGoogleTasks(
    private val store: DesktopStore,
    private val repository: DesktopRepository,
    private val scope: CoroutineScope
) {
    data class State(val email: String? = null, val status: String? = null, val busy: Boolean = false,
                     val calendarKey: String? = null, val snapshot: String? = null) {
        override fun toString() = "GoogleState(redacted)"
    }

    private val secrets = SecretStore(store)
    private val clientId = System.getenv("GMTASK_GOOGLE_CLIENT_ID").orEmpty().trim()
    private val clientSecret = System.getenv("GMTASK_GOOGLE_CLIENT_SECRET").orEmpty().trim()
    val configured = secrets.isEncrypted && clientId.isNotEmpty() && clientSecret.isNotEmpty()
    private val unavailable = when {
        !secrets.isEncrypted -> "اتصال حساب در نسخهٔ ویندوز در دسترس است."
        !configured -> "برای اتصال، شناسهٔ OAuth نسخهٔ دسکتاپ را تنظیم کنید."
        else -> null
    }
    private val lock = Mutex()
    private val mutableState = MutableStateFlow(State(status = unavailable))
    val state = mutableState.asStateFlow()

    init {
        if (configured) scope.launch(Dispatchers.IO) {
            while (true) {
                lock.withLock { synchronize() }
                delay(30 * 60 * 1000L)
            }
        }
    }

    fun connect(calendar: Boolean = false) = launchAction {
        val previous = session()
        val before = store.getSetting(GOOGLE_TASK_SESSION)
        val old = mutableState.value
        mutableState.value = old.copy(status = "مجوز دسترسی را در مرورگر تأیید کنید.", busy = true)
        try {
            val tokens = authorize(calendar)
            check(GoogleScopes.allows(tokens.grantedScopes, calendar))
            val round = GoogleTaskRound(UrlConnectionGoogleHttp(), tokens.accessToken)
            val account = round.account()
            check(previous == null || previous.getString("sub") == account.subject)
            val value = JSONObject().put("sub", account.subject).put("email", account.email)
                .put("calendar", calendar).put("refresh", requireNotNull(tokens.refreshToken))
            store.transaction {
                check(getSetting(GOOGLE_TASK_SESSION) == before)
                secrets.put(GOOGLE_TASK_SESSION, value.toString())
            }
            synchronize()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutableState.value = old.copy(status = "اتصال انجام نشد. مجوز حساب و تنظیمات OAuth را بررسی کنید.")
        }
    }

    fun editCalendar(key: String, before: String?, book: CalendarBook) = scope.launch(Dispatchers.IO) {
        lock.withLock {
            try {
                val raw = book.encode()
                store.transaction {
                    val session = requireNotNull(session())
                    check(session.optBoolean("calendar") && CalendarBook.key(session.getString("sub")) == key)
                    check(calendarSnapshot(key) == before)
                    saveCalendarSnapshot(key, raw)
                }
                mutableState.value = mutableState.value.copy(snapshot = raw)
                synchronize()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(status = "تقویم تغییر کرده است. دوباره بررسی کنید.")
            }
        }
    }

    fun syncNow() = launchAction { synchronize() }

    fun disconnect() = scope.launch(Dispatchers.IO) {
        lock.withLock {
            secrets.put(GOOGLE_TASK_SESSION, null)
            mutableState.value = State(status = unavailable)
        }
    }

    private fun launchAction(block: suspend () -> Unit) = scope.launch(Dispatchers.IO) {
        if (!configured || !lock.tryLock()) return@launch
        try {
            block()
        } finally {
            lock.unlock()
        }
    }

    private fun session() = secrets.get(GOOGLE_TASK_SESSION)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private suspend fun synchronize() {
        val stored = store.getSetting(GOOGLE_TASK_SESSION)
        val session = session()
        if (stored == null || session == null) {
            mutableState.value = State(status = if (stored != null) "دوباره حساب گوگل را متصل کنید." else unavailable)
            return
        }
        val email = session.getString("email")
        val subject = session.getString("sub")
        val key = if (session.optBoolean("calendar")) CalendarBook.key(subject) else null
        val before = key?.let(store::calendarSnapshot)
        mutableState.value = State(email, "در حال همگام‌سازی…", true, key, before)
        try {
            val refresh = session.getString("refresh")
            val tokens = exchange(GoogleOAuth.refreshBody(clientId, clientSecret, refresh), refresh)
            val current = store.transaction {
                check(getSetting(GOOGLE_TASK_SESSION) == stored)
                if (tokens.refreshToken != refresh) {
                    secrets.put(GOOGLE_TASK_SESSION, session.put("refresh", tokens.refreshToken).toString())
                }
                requireNotNull(getSetting(GOOGLE_TASK_SESSION))
            }
            val round = GoogleTaskRound(UrlConnectionGoogleHttp(), tokens.accessToken)
            val summary = round.run(session.getString("sub"), DesktopTasks(store, current))
            if (summary.added > 0 || summary.changed > 0) repository.onLocalChange()
            var message = summary.message()
            if (key != null) {
                val result = CalendarRound(UrlConnectionGoogleHttp(), tokens.accessToken).run(
                    subject, CalendarBook.decode(before), { store.getSetting(GOOGLE_TASK_SESSION) == current })
                val raw = result.encode()
                store.transaction {
                    check(getSetting(GOOGLE_TASK_SESSION) == current && calendarSnapshot(key) == before)
                    saveCalendarSnapshot(key, raw)
                }
                mutableState.value = mutableState.value.copy(snapshot = raw)
                message += " · تقویم: ${result.entries.size} رویداد، ${result.entries.count { it.conflict }} تعارض"
            }
            mutableState.value = mutableState.value.copy(status = message, busy = false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutableState.value = mutableState.value.copy(busy = false, status = "همگام‌سازی کامل نشد. اینترنت و مجوز حساب را بررسی کنید.")
        } finally {
            repository.reload()
        }
    }

    private suspend fun authorize(calendar: Boolean): GoogleTokens {
        val pkce = Pkce.create()
        val state = Pkce.newState()
        ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { listener ->
            listener.soTimeout = 1_000
            val redirect = "http://127.0.0.1:${listener.localPort}/callback"
            Desktop.getDesktop().browse(URI(GoogleOAuth.authorizationUrl(clientId, redirect, GoogleScopes.sync(calendar), pkce, state)))
            val deadline = System.nanoTime() + 180_000_000_000L
            while (System.nanoTime() < deadline) {
                coroutineContext.ensureActive()
                val socket = try { listener.accept() } catch (_: SocketTimeoutException) { continue }
                val code = socket.use {
                    it.soTimeout = 2_000
                    try {
                        val input = it.getInputStream().buffered()
                        val firstLine = StringBuilder()
                        while (firstLine.length < 8192 && System.nanoTime() < deadline) {
                            val byte = input.read()
                            if (byte < 0 || byte == '\n'.code) break
                            firstLine.append(byte.toChar())
                        }
                        val request = firstLine.toString().trimEnd().split(' ')
                        val query = request.getOrNull(1)?.takeIf { target -> target.startsWith("/callback?") }
                            ?.substringAfter('?')
                        val result = if (request.size == 3 && request[0] == "GET" && query != null)
                            GoogleOAuth.parseRedirect(query, state) else null
                        val ok = result?.isSuccess == true
                        val body = if (ok) "Return to GMTask to finish connecting." else "No authorization was received. Return to GMTask."
                        val status = if (ok) "200 OK" else "400 Bad Request"
                        it.getOutputStream().write(
                            "HTTP/1.1 $status\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${body.length}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n$body"
                                .toByteArray(Charsets.US_ASCII)
                        )
                        result?.getOrNull()
                    } catch (_: IOException) { null }
                }
                if (code != null) {
                    return exchange(GoogleOAuth.codeExchangeBody(clientId, clientSecret, code, redirect, pkce.verifier))
                }
            }
            throw IOException("Authorization timed out")
        }
    }

    private fun exchange(form: String, previous: String? = null): GoogleTokens {
        val connection = URL(GoogleOAuth.TOKEN_ENDPOINT).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode != 200) throw IOException("Google authorization failed")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return GoogleOAuth.parseTokens(body, System.currentTimeMillis(), previous)
        } finally {
            connection.disconnect()
        }
    }
}

private class DesktopTasks(private val store: DesktopStore, private val session: String) : GoogleTaskStore {
    override suspend fun linked(id: String) = store.transaction {
        check(getSetting(GOOGLE_TASK_SESSION) == session)
        val task = taskBySyncId(id) ?: return@transaction null
        googleTaskLink(id)?.let { task to it }
    }

    override suspend fun importOnce(task: TaskEntity, link: GoogleLink) = store.importGoogleTask(task, link, session)

    override suspend fun commit(change: TaskSyncCommit) = store.commitGoogleTask(change, session)
}
