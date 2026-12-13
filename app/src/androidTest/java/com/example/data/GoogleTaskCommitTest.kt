package com.example.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.googlesync.LinkedTaskSync
import com.example.googlesync.SyncedTaskFields
import com.example.googlesync.TaskSyncCommit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GoogleTaskCommitTest {
    @Test fun disconnectOrLocalChangeInvalidatesInFlightResponse() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val initial = TaskEntity(title = "قبل", dueDateJalali = "1403/07/01", dueTime = "09:30")
            val task = initial.copy(id = db.taskDao().insertTask(initial))
            val fields = SyncedTaskFields.fromLocal(task, null)
            val link = GoogleLink("tasks", task.syncId, "t", "l", "a", 10, fields.toJson())
            val ready = LinkedTaskSync.Result.Ready(fields.copy(title = "بعد"), "b", 20, true)
            val change = TaskSyncCommit(task, link, ready, task.updatedAt + 1)
            db.googleSyncDao().upsertLink(link)
            db.googleSyncDao().clearLinks()
            assertFalse(db.commitGoogleTask(change))
            db.googleSyncDao().upsertLink(link)
            assertTrue(db.commitGoogleTask(change))
            assertEquals(change.nextTask, db.taskDao().getTaskBySyncId(task.syncId))
            assertEquals(change.nextLink, db.googleSyncDao().linkForLocal("tasks", task.syncId))
            assertFalse(db.commitGoogleTask(change))
        } finally {
            db.close()
        }
    }
}
