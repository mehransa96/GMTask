package com.example.sync

import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.sync.MergeDecision.APPLY_REMOTE
import com.example.sync.MergeDecision.DELETE_LOCAL
import com.example.sync.MergeDecision.IGNORE
import com.example.sync.MergeDecision.KEEP_LOCAL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SyncMergeTest {

    private fun remote(updatedAt: Long, deleted: Boolean = false) =
        SyncMapper.RemoteHeader("s1", updatedAt, deleted)

    @Test
    fun newRemoteItemIsInserted() {
        assertEquals(APPLY_REMOTE, SyncConflictResolver.decide(null, null, remote(10)))
    }

    @Test
    fun remoteDeletionOfUnknownItemIsIgnored() {
        assertEquals(IGNORE, SyncConflictResolver.decide(null, null, remote(10, deleted = true)))
    }

    @Test
    fun pendingLocalDeletionIsNotUndoneByOlderRemote() {
        assertEquals(IGNORE, SyncConflictResolver.decide(null, 20, remote(10)))
        // ...but a remote edit made after our deletion wins.
        assertEquals(APPLY_REMOTE, SyncConflictResolver.decide(null, 5, remote(10)))
    }

    @Test
    fun lastWriteWins() {
        assertEquals(APPLY_REMOTE, SyncConflictResolver.decide(10, null, remote(11)))
        assertEquals(KEEP_LOCAL, SyncConflictResolver.decide(12, null, remote(11)))
        assertEquals(KEEP_LOCAL, SyncConflictResolver.decide(11, null, remote(11))) // own echo
    }

    @Test
    fun deletionVersusEdit() {
        assertEquals(DELETE_LOCAL, SyncConflictResolver.decide(10, null, remote(11, deleted = true)))
        assertEquals(KEEP_LOCAL, SyncConflictResolver.decide(12, null, remote(11, deleted = true)))
    }

    @Test
    fun taskRoundTripPreservesEveryField() {
        val task = TaskEntity(
            id = 7, title = "جلسه", description = "d", category = "کاری", categoryColor = "#123456",
            priority = TaskPriority.URGENT, dueDateJalali = "1404/01/15", dueTime = "09:30",
            isCompleted = true, completedTimestamp = 99L, hasAlarm = true,
            recurrence = TaskRecurrence.WEEKLY, recurrenceInterval = 2, recurrenceDaysOfWeek = "0,2",
            recurrenceEndDateJalali = "1404/12/29", recurrenceCount = 5, recurrenceCurrentIndex = 3,
            parentRecurringTaskId = 3, createdAt = 1L, syncId = "abc", updatedAt = 50L, isDirty = true
        )
        val map = SyncMapper.taskToRemote(task, parentSyncId = "root")
        assertEquals("root", map["parentSyncId"])
        val back = SyncMapper.remoteToTask("abc", map, localId = 42, parentLocalId = 9)!!
        assertEquals(task.copy(id = 42, parentRecurringTaskId = 9, isDirty = false), back)
    }

    @Test
    fun noteRoundTripKeepsTitleAndColor() {
        // Regression: the old sync dropped title and tagColorHex and overwrote them with defaults.
        val note = NoteEntity(id = 3, title = "ایده", dateJalali = "1404/02/02", content = "c",
            tags = "a,b", tagColorHex = "#EF4444", updatedAt = 77L, syncId = "n1", isDirty = true)
        val back = SyncMapper.remoteToNote("n1", SyncMapper.noteToRemote(note), localId = 3)!!
        assertEquals(note.copy(isDirty = false), back)
    }

    @Test
    fun malformedDocumentsAreRejectedOrDefaulted() {
        assertNull(SyncMapper.remoteToTask("x", mapOf("title" to "t"), 0, null))
        val t = SyncMapper.remoteToTask("x", mapOf(
            "title" to "t", "dueDateJalali" to "1404/01/01", "priority" to "BOGUS",
            "recurrence" to 5, "recurrenceInterval" to -3L
        ), 0, null)!!
        assertEquals(TaskPriority.MEDIUM, t.priority)
        assertEquals(TaskRecurrence.NONE, t.recurrence)
        assertEquals(1, t.recurrenceInterval)
        assertEquals("x", t.syncId) // falls back to document id
        assertFalse(t.isDirty)
    }

    @Test
    fun tombstoneHeader() {
        val h = SyncMapper.header("z", SyncMapper.tombstoneToRemote("z", 123L))
        assertEquals(SyncMapper.RemoteHeader("z", 123L, true), h)
    }
}
