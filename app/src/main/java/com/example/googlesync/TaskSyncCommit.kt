package com.example.googlesync

import com.example.data.GoogleLink
import com.example.data.TaskEntity

/** A change prepared outside SQLite. Both rows must still match when the transaction starts. */
class TaskSyncCommit(
    val before: TaskEntity,
    val link: GoogleLink,
    result: LinkedTaskSync.Result.Ready,
    now: Long
) {
    init {
        require(link.service == GoogleLink.SERVICE_TASKS && link.localSyncId == before.syncId)
        require(before.syncId.isNotBlank() && link.remoteParentId.isNotBlank() && link.remoteId.isNotBlank())
    }

    private val fields = result.snapshot
    val nextLink = link.copy(
        etag = result.etag, remoteUpdatedAt = result.remoteUpdatedAt, baseJson = fields.toJson()
    )
    val nextTask = if (!result.updateLocal) before else before.copy(
        title = fields.title,
        description = fields.notes,
        dueDateJalali = fields.dueDateJalali ?: fields.localDue ?: before.dueDateJalali,
        isCompleted = fields.completed,
        completedTimestamp = when {
            !fields.completed -> null
            before.isCompleted -> before.completedTimestamp
            else -> result.remoteUpdatedAt
        },
        updatedAt = maxOf(now, before.updatedAt + 1),
        isDirty = true
    )
}
