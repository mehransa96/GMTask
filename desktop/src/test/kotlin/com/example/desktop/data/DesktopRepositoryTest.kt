package com.example.desktop.data

import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.SyncTombstone
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DesktopRepositoryTest {
    private val dir: File = Files.createTempDirectory("gmtask").toFile()
    private val store = DesktopStore(File(dir, "test.db"))
    private var now = 1_000L
    private val repo = DesktopRepository(store, clock = { now }, today = { JalaliDate(1405, 7, 8) })

    @After
    fun tearDown() {
        store.close()
        dir.deleteRecursively()
    }

    @Test
    fun rowsRoundTripThroughSqliteWithEveryField() {
        val task = TaskEntity(
            title = "جلسه", description = "توضیح", category = "کاری", categoryColor = "#FF0000",
            priority = TaskPriority.URGENT, dueDateJalali = "1405/07/08", dueTime = "09:30",
            hasAlarm = true, recurrence = TaskRecurrence.WEEKLY, recurrenceInterval = 2,
            recurrenceDaysOfWeek = "0,2", recurrenceEndDateJalali = "1405/12/29", recurrenceCount = 5,
            createdAt = 42L
        )
        val id = repo.saveTask(task)
        val stored = store.taskById(id)!!
        assertEquals(task.copy(id = id, updatedAt = stored.updatedAt, isDirty = true), stored)
        assertTrue(stored.isDirty)
    }

    @Test
    fun writesAreStampedMonotonicallyAndKeepIdentity() {
        val id = repo.saveTask(TaskEntity(title = "a", dueDateJalali = "1405/07/08", updatedAt = 0L, createdAt = 7L))
        val first = store.taskById(id)!!
        assertEquals(1_000L, first.updatedAt)

        // Clock did not advance: the second write still moves updatedAt forward.
        repo.saveTask(first.copy(title = "b", syncId = "someone-elses-id", createdAt = 99L))
        val second = store.taskById(id)!!
        assertEquals(1_001L, second.updatedAt)
        assertEquals("b", second.title)
        assertEquals(first.syncId, second.syncId)
        assertEquals(7L, second.createdAt)
    }

    @Test
    fun deleteLeavesTombstoneAndReAddCancelsIt() {
        val id = repo.saveTask(TaskEntity(title = "a", dueDateJalali = "1405/07/08"))
        val task = store.taskById(id)!!
        repo.deleteTask(task)
        assertNull(store.taskById(id))
        assertEquals(listOf(task.syncId), store.tombstones().map { it.syncId })
        assertEquals(SyncTombstone.TYPE_TASK, store.tombstones().single().entityType)

        repo.saveTask(task.copy(id = 0L)) // undo
        assertTrue(store.tombstones().isEmpty())
    }

    @Test
    fun completingARecurringTaskCreatesTheNextOccurrenceOnce() {
        val id = repo.saveTask(TaskEntity(title = "ورزش", dueDateJalali = "1405/07/08", recurrence = TaskRecurrence.DAILY))
        val task = store.taskById(id)!!
        val next = repo.setCompleted(task, true)
        assertNotNull(next)
        assertEquals("1405/07/09", next!!.dueDateJalali)
        assertEquals(id, next.parentRecurringTaskId)

        // Reopening and completing again must not create a duplicate for the same date.
        repo.setCompleted(store.taskById(id)!!, false)
        assertNull(repo.setCompleted(store.taskById(id)!!, true))
        assertEquals(2, store.allTasks().size)
    }

    @Test
    fun markCleanOnlyWhenNotEditedDuringUpload() {
        val id = repo.saveTask(TaskEntity(title = "a", dueDateJalali = "1405/07/08"))
        val uploaded = store.taskById(id)!!
        now += 10
        repo.saveTask(uploaded.copy(title = "edited while uploading"))
        store.markTaskClean(uploaded.syncId, uploaded.updatedAt)
        assertTrue(store.taskById(id)!!.isDirty)
        store.markTaskClean(uploaded.syncId, store.taskById(id)!!.updatedAt)
        assertFalse(store.taskById(id)!!.isDirty)
    }

    @Test
    fun notesAreStampedAndDeletedWithTombstones() {
        val id = repo.saveNote(NoteEntity(title = "ایده", dateJalali = "1405/07/08", content = "متن", updatedAt = 0L))
        val note = store.noteById(id)!!
        assertTrue(note.isDirty)
        assertEquals(1_000L, note.updatedAt)
        repo.deleteNote(note)
        assertNull(store.noteById(id))
        assertEquals(SyncTombstone.TYPE_NOTE, store.tombstones().single().entityType)
        assertTrue(repo.notes.value.isEmpty())
    }

    @Test
    fun settingsPersist() {
        store.setSetting("k", "v")
        assertEquals("v", store.getSetting("k"))
        store.setSetting("k", null)
        assertNull(store.getSetting("k"))
    }
}
