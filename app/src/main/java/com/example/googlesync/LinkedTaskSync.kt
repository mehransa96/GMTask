package com.example.googlesync

import com.example.data.TaskEntity
import java.io.IOException

/**
 * Reconciles a previously linked task on an IO thread. The caller owns the account-scoped
 * link and must commit a Ready result only if the local revision is still current.
 * Never infer a deletion from a failed request or rewrite a local-only field.
 */
class LinkedTaskSync(private val api: GoogleTasksApi) {
    sealed interface Result {
        data class Ready(
            val snapshot: SyncedTaskFields,
            val etag: String,
            val remoteUpdatedAt: Long,
            val updateLocal: Boolean
        ) : Result
        data class Conflict(val fields: Set<String>, val remote: GoogleTask) : Result
        object DeletedRemotely : Result
        object TooLong : Result
    }

    fun reconcile(listId: String, taskId: String, local: TaskEntity, base: SyncedTaskFields): Result {
        require(listId.isNotBlank() && taskId.isNotBlank())
        val fields = SyncedTaskFields.fromLocal(local, base)
        repeat(2) { attempt ->
            val remote = api.getTask(listId, taskId)
            if (remote.id != taskId) throw IOException("Unexpected Google task")
            if (remote.deleted) return Result.DeletedRemotely
            validate(remote)
            val merge = TaskFieldMerge.merge(
                base, fields, SyncedTaskFields.fromRemote(remote), local.updatedAt, remote.updatedAt
            )
            if (merge.conflicts.isNotEmpty()) return Result.Conflict(merge.conflicts, remote)
            val merged = merge.merged
            val saved = if (merge.updateRemote) {
                if (merged.title.length > GoogleTasksApi.MAX_TITLE || merged.notes.length > GoogleTasksApi.MAX_NOTES) {
                    return Result.TooLong
                }
                val date = merged.dueDateJalali?.let {
                    GoogleDates.jalaliToIsoDate(it) ?: throw IOException("Invalid local task date")
                }
                val update = remote.copy(
                    title = merged.title, notes = merged.notes, completed = merged.completed, dueDate = date
                )
                try {
                    api.patchTask(listId, update, remote.etag)
                } catch (e: GoogleApiException) {
                    // Pull and merge again exactly once. Never retry an ambiguous transport failure.
                    if (e.isConflict && attempt == 0) return@repeat
                    throw e
                }
            } else remote
            validate(saved)
            if (saved.id != taskId || saved.deleted || SyncedTaskFields.fromRemote(saved) != merged) {
                throw IOException("Unconfirmed Google task update")
            }
            val snapshot = if (merged.dueDateJalali == null) merged.copy(localDue = local.dueDateJalali) else merged
            return Result.Ready(snapshot, saved.etag, saved.updatedAt, merge.updateLocal)
        }
        error("Unreachable retry state")
    }

    private fun validate(task: GoogleTask) {
        if (task.etag.isBlank() || task.etag == "*" || task.updatedAt <= 0) {
            throw IOException("Missing Google task revision")
        }
    }
}
