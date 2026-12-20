package com.example.google

import android.accounts.Account
import android.content.Context
import androidx.room.withTransaction
import androidx.work.*
import com.example.data.*
import com.example.googlesync.*
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal const val SUBJECT = "google.tasks.subject"
internal const val CALENDAR = "google.calendar.active"
internal const val EMAIL = "google.tasks.email"
internal const val STATUS = "google.tasks.status"
private const val PERIODIC = "google.tasks.periodic"
private const val MANUAL = "google.tasks.manual"

internal fun authorization(email: String?, calendar: Boolean) = AuthorizationRequest.builder()
    .setRequestedScopes(GoogleScopes.sync(calendar).map { Scope(it) })
    .apply { if (email != null) setAccount(Account(email, "com.google")) }
    .build()

internal suspend fun connectTasks(context: Context, token: String, calendar: Boolean) = withContext(Dispatchers.IO) {
    val account = GoogleTaskRound(UrlConnectionGoogleHttp(), token).account()
    val db = AppDatabase.getDatabase(context)
    db.withTransaction {
        val dao = db.googleSyncDao()
        val current = dao.state(SUBJECT)
        check(current == null || current == account.subject)
        dao.putState(GoogleSyncState(SUBJECT, account.subject))
        if (calendar) dao.putState(GoogleSyncState(CALENDAR, CalendarBook.key(account.subject)))
        else dao.deleteState(CALENDAR)
        dao.putState(GoogleSyncState(EMAIL, account.email))
        dao.putState(GoogleSyncState(STATUS, "در صف همگام‌سازی"))
    }
    val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        PERIODIC, ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<GoogleTasksWorker>(30, TimeUnit.MINUTES).setConstraints(constraints).build()
    )
    syncTasksNow(context)
}

internal fun syncTasksNow(context: Context) {
    WorkManager.getInstance(context).enqueueUniqueWork(
        MANUAL, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<GoogleTasksWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
    )
}

internal suspend fun disconnectTasks(context: Context) {
    val db = AppDatabase.getDatabase(context)
    db.withTransaction {
        val dao = db.googleSyncDao()
        dao.deleteState(CALENDAR)
        dao.deleteState(SUBJECT)
        dao.deleteState(EMAIL)
        dao.deleteState(STATUS)
    }
    WorkManager.getInstance(context).apply {
        cancelUniqueWork(PERIODIC)
        cancelUniqueWork(MANUAL)
    }
}

private class RoomTasks(val db: AppDatabase, val subject: String) : GoogleTaskStore {
    private suspend fun active() = check(db.googleSyncDao().state(SUBJECT) == subject)

    override suspend fun linked(id: String) = db.withTransaction {
        active()
        val task = db.taskDao().getTaskBySyncId(id) ?: return@withTransaction null
        db.googleSyncDao().linkForLocal("tasks", id)?.let { task to it }
    }

    override suspend fun importOnce(task: TaskEntity, link: GoogleLink) = db.withTransaction {
        active()
        val dao = db.googleSyncDao()
        if (dao.linkForLocal("tasks", task.syncId) != null || dao.linkForRemote("tasks", link.remoteId) != null ||
            db.taskDao().getTaskBySyncId(task.syncId) != null || dao.isDeleted(task.syncId)
        ) return@withTransaction false
        db.taskDao().insertTask(task)
        dao.upsertLink(link)
        true
    }

    override suspend fun commit(change: TaskSyncCommit) = db.withTransaction {
        active()
        db.commitGoogleTask(change)
    }
}

class GoogleTasksWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object { private val running = java.util.concurrent.atomic.AtomicBoolean() }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!running.compareAndSet(false, true)) return@withContext Result.retry()
        try {
            val db = AppDatabase.getDatabase(applicationContext)
            val dao = db.googleSyncDao()
            val subject = dao.state(SUBJECT) ?: return@withContext Result.success()
            val email = dao.state(EMAIL) ?: return@withContext Result.success()
            suspend fun report(text: String) = db.withTransaction {
                if (dao.state(SUBJECT) == subject) dao.putState(GoogleSyncState(STATUS, text))
            }
            try {
                report("در حال همگام‌سازی…")
                val key = dao.state(CALENDAR)?.takeIf { it == CalendarBook.key(subject) }
                val grant = Tasks.await(Identity.getAuthorizationClient(applicationContext)
                    .authorize(authorization(email, key != null)), 45, TimeUnit.SECONDS)
                val token = grant.accessToken
                if (grant.hasResolution() || token.isNullOrBlank() || !GoogleScopes.allows(grant.grantedScopes, key != null)) {
                    report("برای ادامه، دسترسی گوگل را دوباره تأیید کنید.")
                    return@withContext Result.success()
                }
                val summary = GoogleTaskRound(UrlConnectionGoogleHttp(), token).run(subject, RoomTasks(db, subject))
                var message = summary.message()
                if (key != null) {
                    val before = dao.state(key)
                    val result = CalendarRound(UrlConnectionGoogleHttp(), token).run(subject, CalendarBook.decode(before), {
                        dao.state(SUBJECT) == subject && dao.state(CALENDAR) == key && dao.state(key) == before
                    })
                    db.withTransaction {
                        if (dao.state(SUBJECT) != subject || dao.state(CALENDAR) != key) return@withTransaction
                        if (dao.state(key) != before) throw java.io.IOException("Concurrent calendar edit")
                        dao.putState(GoogleSyncState(key, result.encode()))
                    }
                    message += " · تقویم: ${result.entries.size} رویداد، ${result.entries.count { it.conflict }} تعارض"
                }
                report(message)
                Result.success()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val retry = if (e is GoogleApiException) e.isTransient else e is java.io.IOException || e is java.util.concurrent.TimeoutException
                report(if (retry) "ارتباط برقرار نشد. بعداً دوباره تلاش می‌شود." else "اتصال حساب و مجوزهای گوگل را بررسی کنید.")
                if (retry && runAttemptCount < 3) Result.retry() else Result.success()
            }
        } finally { running.set(false) }
    }
}
