package com.example.data

import androidx.room.withTransaction
import com.example.googlesync.TaskSyncCommit

/** Refuse stale network responses after a disconnect, relink or concurrent local edit. */
suspend fun AppDatabase.commitGoogleTask(change: TaskSyncCommit): Boolean = withTransaction {
    val link = change.link
    if (googleSyncDao().linkForLocal(link.service, link.localSyncId) != link ||
        taskDao().getTaskBySyncId(link.localSyncId) != change.before
    ) return@withTransaction false
    if (change.nextTask != change.before) taskDao().updateTask(change.nextTask)
    googleSyncDao().upsertLink(change.nextLink)
    true
}
