package com.example.googlesync

import com.example.data.GoogleLink
import com.example.data.TaskEntity
import com.example.desktop.data.DesktopStore
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class TaskSyncCommitTest {
    @Test fun transactionPreservesLocalFieldsAndRejectsStaleResults() {
        val db = Files.createTempFile("task-sync", ".db")
        try {
            DesktopStore(db.toFile()).use { store ->
                val task = TaskEntity(title = "خرید", dueDateJalali = "1403/07/01", tags = "خانه",
                    hasAlarm = true, dueTime = "10:45", isDirty = false)
                store.upsertTask(task)
                val before = store.taskBySyncId(task.syncId)!!
                val base = SyncedTaskFields.fromLocal(before, null)
                val link = GoogleLink("tasks", before.syncId, "remote", "list", "a", 1, base.toJson())
                store.insertGoogleTaskLink(link)
                val ready = LinkedTaskSync.Result.Ready(base.copy(title = "خرید نان"), "b", 2, true)
                val change = TaskSyncCommit(before, link, ready, before.updatedAt + 1)
                assertTrue(store.commitGoogleTask(change))
                val saved = store.taskBySyncId(task.syncId)!!
                assertEquals(before.copy(title = "خرید نان", isDirty = true, updatedAt = before.updatedAt + 1), saved)
                assertEquals(change.nextLink, store.googleTaskLink(task.syncId))
                assertFalse(store.commitGoogleTask(change))
                val pending = TaskSyncCommit(saved, change.nextLink, ready.copy(etag = "c"), saved.updatedAt + 1)
                store.upsertTask(saved.copy(title = "ویرایش همزمان"))
                assertFalse(store.commitGoogleTask(pending))
                assertEquals(change.nextLink, store.googleTaskLink(task.syncId))
                assertEquals("ویرایش همزمان", store.taskBySyncId(task.syncId)!!.title)
            }
        } finally {
            Files.deleteIfExists(db)
        }
    }
}
