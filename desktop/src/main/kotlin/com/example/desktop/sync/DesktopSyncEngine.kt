package com.example.desktop.sync

import com.example.data.NoteEntity
import com.example.data.SyncTombstone
import com.example.data.TaskEntity
import com.example.sync.AccountSwitch
import com.example.desktop.data.DesktopRepository
import com.example.desktop.data.DesktopStore
import com.example.desktop.security.SecretStore
import com.example.sync.MergeDecision
import com.example.sync.SyncConflictResolver
import com.example.sync.SyncMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.IOException

enum class SyncPhase { IDLE, SYNCING, SUCCESS, ERROR }

data class DesktopSyncStatus(
    val phase: SyncPhase = SyncPhase.IDLE,
    val message: String = "",
    val lastSyncMillis: Long = 0L,
    val accountEmail: String? = null,
    val configured: Boolean = false,
    val lastChanges: Int = 0
)

/**
 * Cloud sync for the desktop app, the same protocol as the Android FirebaseSyncManager, so the
 * phone and the PC exchange data through the user's Firestore space:
 *  1. upload pending deletions (tombstones) and dirty rows as merge-writes stamped with the
 *     server time; a row's dirty flag is cleared only if it did not change meanwhile;
 *  2. download documents changed since the last server-time cursor (with a one-minute overlap)
 *     and merge each with [SyncConflictResolver] (last write wins, tombstones respected,
 *     fingerprint tie-break) using the shared [SyncMapper] wire format.
 * Every step is idempotent, so an interrupted round is completed by the next one.
 */
class DesktopSyncEngine(
    private val store: DesktopStore,
    private val repository: DesktopRepository,
    private val http: JsonHttp = JdkJsonHttp(),
    private val clock: () -> Long = System::currentTimeMillis,
    /** Sign-in sessions hold a Firebase refresh token, so they are kept encrypted (DPAPI on Windows). */
    private val secrets: SecretStore = SecretStore(store)
) {
    private val lock = Any()
    private val _status = MutableStateFlow(DesktopSyncStatus())
    val status: StateFlow<DesktopSyncStatus> = _status.asStateFlow()

    init {
        _status.value = DesktopSyncStatus(
            lastSyncMillis = store.getSetting(KEY_LAST_SYNC)?.toLongOrNull() ?: 0L,
            accountEmail = session()?.email,
            configured = config()?.isComplete == true
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Configuration and account
    // ---------------------------------------------------------------------------------------------

    fun config(): FirebaseConfig? {
        val key = store.getSetting(KEY_API_KEY) ?: return null
        val project = store.getSetting(KEY_PROJECT_ID) ?: return null
        val cfg = FirebaseConfig(apiKey = key, projectId = project)
        return store.getSetting(KEY_EMULATOR_HOST)?.let { host ->
            // Local emulators (tests/development): http://host:9099 for auth, :8080 for Firestore.
            cfg.copy(
                authBaseUrl = "http://$host:9099/identitytoolkit.googleapis.com",
                tokenBaseUrl = "http://$host:9099/securetoken.googleapis.com",
                firestoreBaseUrl = "http://$host:8080"
            )
        } ?: cfg
    }

    fun saveConfig(apiKey: String, projectId: String) {
        store.setSetting(KEY_API_KEY, apiKey.trim())
        store.setSetting(KEY_PROJECT_ID, projectId.trim())
        _status.update { it.copy(configured = config()?.isComplete == true) }
    }

    /** Test/development hook: route traffic to the Firebase emulators on [host]. */
    fun useEmulator(host: String?) = store.setSetting(KEY_EMULATOR_HOST, host)

    private fun session(): AuthSession? = secrets.get(KEY_SESSION)?.let { raw ->
        runCatching {
            val o = JSONObject(raw)
            AuthSession(o.getString("uid"), o.getString("email"), o.getString("idToken"), o.getString("refreshToken"), o.getLong("expiresAt"))
        }.getOrNull()
    }

    private fun saveSession(s: AuthSession?) {
        secrets.put(
            KEY_SESSION,
            s?.let {
                JSONObject().put("uid", it.uid).put("email", it.email).put("idToken", it.idToken)
                    .put("refreshToken", it.refreshToken).put("expiresAt", it.expiresAtMillis).toString()
            }
        )
        _status.update { it.copy(accountEmail = s?.email) }
    }

    fun signIn(email: String, password: String, createAccount: Boolean): Result<Unit> = runCatching {
        val cfg = config()?.takeIf { it.isComplete } ?: throw IllegalStateException(MSG_NOT_CONFIGURED)
        val auth = FirebaseAuthClient(cfg, http, clock)
        val s = if (createAccount) auth.signUp(email.trim(), password) else auth.signIn(email.trim(), password)
        onSignedIn(s)
    }.onFailure { e -> _status.update { it.copy(phase = SyncPhase.ERROR, message = describe(e)) } }

    fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        val cfg = config()?.takeIf { it.isComplete } ?: throw IllegalStateException(MSG_NOT_CONFIGURED)
        FirebaseAuthClient(cfg, http, clock).sendPasswordReset(email.trim())
    }

    private fun onSignedIn(s: AuthSession) = synchronized(lock) {
        val previousUid = store.getSetting(KEY_LAST_UID)
        when (AccountSwitch.decide(previousUid, s.uid)) {
            // First account on this PC: upload everything created offline.
            AccountSwitch.FIRST_ACCOUNT -> store.markAllDirty()
            AccountSwitch.SAME_ACCOUNT -> Unit
            // The rows here belong to the previous account (whose cloud copy stays intact).
            // Keeping them would upload their pending changes, and any later edit, into this
            // account; the new account starts from its own full download instead.
            AccountSwitch.OTHER_ACCOUNT -> {
                store.wipeData()
                repository.reload()
            }
        }
        if (previousUid != s.uid) {
            store.setSetting(KEY_LAST_UID, s.uid)
            store.setSetting(cursorKey(TASKS), null)
            store.setSetting(cursorKey(NOTES), null)
        }
        store.setSetting(KEY_LAST_EMAIL, s.email)
        saveSession(s)
    }

    /**
     * The account whose data is on this PC when it is not the one [email] would sign in to,
     * so the UI can say that signing in will replace it. Null when no other account's data is here.
     */
    fun otherAccountDataOwner(email: String): String? {
        val lastEmail = store.getSetting(KEY_LAST_EMAIL) ?: return null
        if (store.getSetting(KEY_LAST_UID).isNullOrEmpty()) return null
        return lastEmail.takeUnless { it.equals(email.trim(), ignoreCase = true) }
    }

    /** Local edits and deletions not yet uploaded (lost if this PC's data is wiped). */
    fun unsyncedChangeCount(): Int = store.unsyncedChangeCount()

    /** Signs out; [wipeLocal] also removes this PC's tasks and notes. */
    fun signOut(wipeLocal: Boolean) {
        saveSession(null)
        if (wipeLocal) {
            store.wipeData()
            store.setSetting(KEY_LAST_UID, null)
            store.setSetting(KEY_LAST_EMAIL, null)
            store.setSetting(cursorKey(TASKS), null)
            store.setSetting(cursorKey(NOTES), null)
            repository.reload()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Sync round
    // ---------------------------------------------------------------------------------------------

    /** One sync round; returns the number of items uploaded plus downloaded. */
    fun syncNow(fullPull: Boolean = false): Result<Int> = synchronized(lock) {
        val cfg = config()?.takeIf { it.isComplete }
            ?: return fail(MSG_NOT_CONFIGURED)
        var s = session() ?: return fail(MSG_SIGN_IN)
        _status.update { it.copy(phase = SyncPhase.SYNCING, message = "در حال همگام‌سازی…") }
        try {
            s = FirebaseAuthClient(cfg, http, clock).fresh(s).also { if (it != s) saveSession(it) }
            val fs = FirestoreRestClient(cfg, http)
            val uploaded = pushTombstones(fs, s) + pushTasks(fs, s) + pushNotes(fs, s)
            val downloaded = pullTasks(fs, s, fullPull) + pullNotes(fs, s, fullPull)
            repository.reload()
            val now = clock()
            store.setSetting(KEY_LAST_SYNC, now.toString())
            _status.update {
                it.copy(phase = SyncPhase.SUCCESS, message = "همگام‌سازی کامل شد", lastSyncMillis = now, lastChanges = uploaded + downloaded)
            }
            Result.success(uploaded + downloaded)
        } catch (e: Exception) {
            repository.reload()
            // A revoked session (password changed, account disabled or deleted) cannot recover
            // by retrying: drop it so the settings show the sign-in form again. Local data stays.
            if (e is FirebaseException && e.code in SESSION_ENDED) saveSession(null)
            _status.update { it.copy(phase = SyncPhase.ERROR, message = describe(e)) }
            Result.failure(e)
        }
    }

    private fun fail(message: String): Result<Int> {
        _status.update { it.copy(phase = SyncPhase.ERROR, message = message) }
        return Result.failure(IllegalStateException(message))
    }

    private fun pushTombstones(fs: FirestoreRestClient, s: AuthSession): Int {
        val tombstones = store.tombstones().filter { it.syncId.isNotBlank() }
        for ((type, group) in tombstones.groupBy { it.entityType }) {
            val collection = if (type == SyncTombstone.TYPE_NOTE) NOTES else TASKS
            for (chunk in group.chunked(BATCH_LIMIT)) {
                fs.mergeWrite(s.idToken, s.uid, collection, chunk.map { it.syncId to SyncMapper.tombstoneToRemote(it.syncId, it.deletedAt) })
                chunk.forEach { store.removeTombstone(it.syncId) }
            }
        }
        return tombstones.size
    }

    private fun pushTasks(fs: FirestoreRestClient, s: AuthSession): Int {
        val dirty = store.dirtyTasks()
        val parentSyncIds = HashMap<Long, String?>()
        for (chunk in com.example.sync.SyncLimits.batches(dirty, com.example.sync.SyncLimits::taskBytes, BATCH_LIMIT)) {
            fs.mergeWrite(s.idToken, s.uid, TASKS, chunk.map { task ->
                val parentSyncId = task.parentRecurringTaskId?.let { pid -> parentSyncIds.getOrPut(pid) { store.taskById(pid)?.syncId } }
                task.syncId to SyncMapper.taskToRemote(task, parentSyncId)
            })
            chunk.forEach { store.markTaskClean(it.syncId, it.updatedAt) }
        }
        return dirty.size
    }

    private fun pushNotes(fs: FirestoreRestClient, s: AuthSession): Int {
        val dirty = store.dirtyNotes()
        // A note too large for one cloud document stays dirty, on this computer only.
        for (chunk in com.example.sync.SyncLimits.batches(dirty, com.example.sync.SyncLimits::noteBytes, BATCH_LIMIT)) {
            fs.mergeWrite(s.idToken, s.uid, NOTES, chunk.map { it.syncId to SyncMapper.noteToRemote(it) })
            chunk.forEach { store.markNoteClean(it.syncId, it.updatedAt) }
        }
        return dirty.size
    }

    private fun fetchChanged(fs: FirestoreRestClient, s: AuthSession, collection: String, fullPull: Boolean): List<RemoteDoc> {
        val cursor = if (fullPull) null else store.getSetting(cursorKey(collection))?.toLongOrNull()
        val after = cursor?.let { it - CURSOR_OVERLAP_MS }
        val result = ArrayList<RemoteDoc>()
        var last: RemoteDoc? = null
        do {
            val page = fs.changedSince(s.idToken, s.uid, collection, after, PAGE_SIZE, last)
            result += page
            last = page.lastOrNull()
        } while (page.size == PAGE_SIZE)
        return result
    }

    private fun saveCursor(collection: String, docs: List<RemoteDoc>) {
        val max = docs.mapNotNull { it.serverUpdatedAtMillis }.maxOrNull() ?: return
        val current = store.getSetting(cursorKey(collection))?.toLongOrNull() ?: 0L
        if (max > current) store.setSetting(cursorKey(collection), max.toString())
    }

    private fun pullTasks(fs: FirestoreRestClient, s: AuthSession, fullPull: Boolean): Int {
        val docs = fetchChanged(fs, s, TASKS, fullPull)
        if (docs.isEmpty()) return 0
        val tombstones = store.tombstones().associateBy { it.syncId }
        var changed = 0
        // Series roots first so children can resolve their parent's local id.
        val ordered = docs.sortedBy { it.data["parentSyncId"] as? String != null }
        store.transaction {
            for (doc in ordered) {
                val header = SyncMapper.header(doc.id, doc.data)
                val local: TaskEntity? = taskBySyncId(header.syncId)
                val tie = local != null && !header.deleted && local.updatedAt == header.updatedAt
                val decision = SyncConflictResolver.decide(
                    local?.updatedAt, tombstones[header.syncId]?.deletedAt, header,
                    localFingerprint = if (tie) SyncMapper.fingerprint(local!!) else null,
                    remoteFingerprint = if (tie) SyncMapper.remoteToTask(doc.id, doc.data, local!!.id, local.parentRecurringTaskId)?.let(SyncMapper::fingerprint) else null
                )
                when (decision) {
                    MergeDecision.APPLY_REMOTE -> {
                        val parentLocalId = (doc.data["parentSyncId"] as? String)?.let { taskBySyncId(it)?.id }
                        val entity = SyncMapper.remoteToTask(doc.id, doc.data, local?.id ?: 0L, parentLocalId) ?: continue
                        upsertTask(entity)
                        removeTombstone(header.syncId)
                        changed++
                    }
                    MergeDecision.DELETE_LOCAL -> if (local != null) { deleteTaskRow(local.id); changed++ }
                    MergeDecision.KEEP_LOCAL, MergeDecision.IGNORE -> Unit
                }
            }
        }
        saveCursor(TASKS, docs)
        return changed
    }

    private fun pullNotes(fs: FirestoreRestClient, s: AuthSession, fullPull: Boolean): Int {
        val docs = fetchChanged(fs, s, NOTES, fullPull)
        if (docs.isEmpty()) return 0
        val tombstones = store.tombstones().associateBy { it.syncId }
        var changed = 0
        store.transaction {
            for (doc in docs) {
                val header = SyncMapper.header(doc.id, doc.data)
                val local: NoteEntity? = noteBySyncId(header.syncId)
                val tie = local != null && !header.deleted && local.updatedAt == header.updatedAt
                val decision = SyncConflictResolver.decide(
                    local?.updatedAt, tombstones[header.syncId]?.deletedAt, header,
                    localFingerprint = if (tie) SyncMapper.fingerprint(local!!) else null,
                    remoteFingerprint = if (tie) SyncMapper.remoteToNote(doc.id, doc.data, local!!.id)?.let(SyncMapper::fingerprint) else null
                )
                when (decision) {
                    MergeDecision.APPLY_REMOTE -> {
                        val entity = SyncMapper.remoteToNote(doc.id, doc.data, local?.id ?: 0L) ?: continue
                        upsertNote(entity)
                        removeTombstone(header.syncId)
                        changed++
                    }
                    MergeDecision.DELETE_LOCAL -> if (local != null) { deleteNoteRow(local.id); changed++ }
                    MergeDecision.KEEP_LOCAL, MergeDecision.IGNORE -> Unit
                }
            }
        }
        saveCursor(NOTES, docs)
        return changed
    }

    private fun describe(e: Throwable): String = when (e) {
        is FirebaseException -> when (e.code) {
            "EMAIL_NOT_FOUND", "INVALID_PASSWORD", "INVALID_LOGIN_CREDENTIALS" -> "ایمیل یا رمز عبور نادرست است."
            "EMAIL_EXISTS" -> "با این ایمیل قبلاً حساب ساخته شده است؛ وارد شوید."
            "USER_DISABLED" -> "این حساب غیرفعال شده است."
            in SESSION_ENDED -> "نشست شما منقضی یا لغو شده است؛ دوباره وارد حساب شوید."
            "PERMISSION_DENIED", "UNAUTHENTICATED" -> "دسترسی رد شد؛ قوانین Firestore پروژه را طبق راهنما منتشر کنید یا دوباره وارد شوید."
            "TOO_MANY_ATTEMPTS_TRY_LATER" -> "تلاش‌های ناموفق زیاد بود؛ چند دقیقه بعد دوباره امتحان کنید."
            "INVALID_EMAIL", "MISSING_EMAIL" -> "نشانی ایمیل معتبر نیست."
            "OPERATION_NOT_ALLOWED" -> "ورود با ایمیل و رمز در پروژه Firebase فعال نیست (Authentication → Sign-in method)."
            "NOT_FOUND" -> "پایگاه داده Firestore در این پروژه ساخته نشده است."
            "CONFIGURATION_NOT_FOUND" -> "سرویس Authentication در پروژه Firebase راه‌اندازی نشده است."
            else -> when {
                e.code.startsWith("WEAK_PASSWORD") -> com.example.calendar.PersianText.toPersianDigits("رمز عبور باید دست‌کم 6 نویسه باشد.")
                e.code.startsWith("API_KEY") || e.code == "INVALID_API_KEY" ->
                    "کلید API پذیرفته نشد؛ Web API Key پروژه را از تنظیمات Firebase وارد کنید (راهنما را ببینید)."
                else -> "خطا در همگام‌سازی ابری (${e.code})"
            }
        }
        is IOException -> "اتصال اینترنت در دسترس نیست؛ دوباره تلاش کنید."
        is IllegalStateException -> e.message ?: "خطای همگام‌سازی"
        else -> "خطای غیرمنتظره در همگام‌سازی"
    }

    companion object {
        const val TASKS = "tasks"
        const val NOTES = "notes"
        private const val BATCH_LIMIT = 400
        private const val PAGE_SIZE = 300
        private const val CURSOR_OVERLAP_MS = 60_000L

        const val MSG_NOT_CONFIGURED = "ابتدا تنظیمات Firebase (کلید API و شناسه پروژه) را در بخش همگام‌سازی وارد کنید."
        const val MSG_SIGN_IN = "برای همگام‌سازی ابری ابتدا وارد حساب کاربری شوید."

        private const val KEY_API_KEY = "firebase.apiKey"
        private const val KEY_PROJECT_ID = "firebase.projectId"
        private const val KEY_EMULATOR_HOST = "firebase.emulatorHost"
        private const val KEY_SESSION = "auth.session"
        private const val KEY_LAST_UID = "sync.lastUid"
        private const val KEY_LAST_EMAIL = "sync.lastEmail"

        /** Auth errors after which the stored session can never work again. */
        private val SESSION_ENDED = setOf(
            "TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_DISABLED", "USER_NOT_FOUND", "INVALID_ID_TOKEN", "CREDENTIAL_TOO_OLD_LOGIN_AGAIN"
        )
        private const val KEY_LAST_SYNC = "sync.lastTime"
        private fun cursorKey(c: String) = "sync.cursor.$c"
    }
}
