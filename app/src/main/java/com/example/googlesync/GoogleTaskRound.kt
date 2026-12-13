package com.example.googlesync

import com.example.calendar.JalaliCalendar
import com.example.data.GoogleLink
import com.example.data.TaskEntity
import org.json.JSONObject
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import java.io.IOException
import java.util.UUID

/** Only the Google default list participates. Unlinked local tasks are never uploaded. */
interface GoogleTaskStore {
    suspend fun linked(id: String): Pair<TaskEntity, GoogleLink>?
    suspend fun importOnce(task: TaskEntity, link: GoogleLink): Boolean
    suspend fun commit(change: TaskSyncCommit): Boolean
}

class GoogleTaskRound(private val http: GoogleHttp, private val token: String) {
    data class Account(val subject: String, val email: String)
    data class Summary(val added: Int, val changed: Int, val review: Int) {
        fun message() = "جدید $added  ·  به‌روز شده $changed  ·  نیازمند بررسی $review"
    }

    fun account(): Account {
        val response = http.send("GET", "https://openidconnect.googleapis.com/v1/userinfo", token)
        if (response.status != 200) throw GoogleApiException.from(response)
        val body = JSONObject(response.body)
        val user = Account(body.getString("sub"), body.getString("email"))
        check(user.subject.isNotBlank() && user.email.isNotBlank() && body.optBoolean("email_verified"))
        return user
    }

    suspend fun run(expectedSubject: String, store: GoogleTaskStore): Summary {
        check(account().subject == expectedSubject) { "account_changed" }
        val api = GoogleTasksApi(http, { token })
        val sync = LinkedTaskSync(api)
        val today = JalaliCalendar.now().formatNumeric()
        var added = 0
        var changed = 0
        var review = 0
        for (remote in api.listTasks("@default")) {
            coroutineContext.ensureActive()
            if (remote.deleted || remote.hidden) continue
            if (remote.id.isBlank() || remote.etag.isBlank() || remote.updatedAt <= 0) {
                throw IOException("Incomplete Tasks revision")
            }
            val id = UUID.nameUUIDFromBytes("gmtask:tasks:$expectedSubject:${remote.id}".toByteArray()).toString()
            val existing = store.linked(id)
            if (existing == null) {
                val fields = SyncedTaskFields.fromRemote(remote)
                val task = TaskEntity(
                    title = fields.title, description = fields.notes, category = "Google Tasks",
                    dueDateJalali = fields.dueDateJalali ?: today,
                    isCompleted = fields.completed, completedTimestamp = remote.completedAt,
                    syncId = id, updatedAt = System.currentTimeMillis()
                )
                val base = if (fields.dueDateJalali == null) fields.copy(localDue = today) else fields
                val link = GoogleLink("tasks", id, remote.id, "@default", remote.etag, remote.updatedAt, base.toJson())
                if (store.importOnce(task, link)) added++ else review++
                continue
            }
            val (local, link) = existing
            val base = SyncedTaskFields.fromJson(link.baseJson)
            if (link.remoteId != remote.id || link.remoteParentId != "@default" || base == null) {
                review++
                continue
            }
            if (link.etag == remote.etag && SyncedTaskFields.fromLocal(local, base) == base.copy(localDue = null)) continue
            // Recurrence and scheduled alarms require a repository-level transition.
            if (local.hasAlarm || local.recurrence != com.example.data.TaskRecurrence.NONE) {
                review++
                continue
            }
            val result = sync.reconcile("@default", remote.id, local, base)
            if (result is LinkedTaskSync.Result.Ready &&
                store.commit(TaskSyncCommit(local, link, result, System.currentTimeMillis()))) changed++ else review++
        }
        return Summary(added, changed, review)
    }
}
