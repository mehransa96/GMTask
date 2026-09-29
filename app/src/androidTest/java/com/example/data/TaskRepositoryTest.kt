package com.example.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calendar.JalaliDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TaskRepository
    private var now = 1_000L
    private val saved = mutableListOf<TaskEntity>()
    private val deleted = mutableListOf<TaskEntity>()

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repo = TaskRepository(
            db = db,
            effects = object : TaskChangeEffects {
                override fun onTasksSaved(tasks: List<TaskEntity>) { saved += tasks }
                override fun onTasksDeleted(tasks: List<TaskEntity>) { deleted += tasks }
            },
            clock = { now },
            today = { JalaliDate(1403, 7, 1) }
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun writesAreStampedDirtyAndSurfaceSideEffects() = runBlocking {
        // updatedAt = max(clock, previous + 1). The entity's own default is the real wall clock,
        // so the fake clock only shows when the incoming value is older (as for rows from disk).
        val id = repo.insertTask(TaskEntity(title = "a", dueDateJalali = "1403/07/01", isDirty = false, updatedAt = 0L))
        val row = db.taskDao().getTaskById(id)!!
        assertTrue(row.isDirty)
        assertEquals(1_000L, row.updatedAt)
        assertEquals(id, saved.single().id)

        // A value ahead of the clock still moves forward, never backwards (LWW needs monotonic stamps).
        repo.updateTask(row.copy(updatedAt = 5_000L))
        assertEquals(5_001L, db.taskDao().getTaskById(id)!!.updatedAt)
    }

    @Test
    fun deleteRecordsTombstoneAndUndoClearsIt() = runBlocking {
        val id = repo.insertTask(TaskEntity(title = "a", dueDateJalali = "1403/07/01"))
        val task = db.taskDao().getTaskById(id)!!
        repo.deleteTask(task)
        assertEquals(task.syncId, db.syncTombstoneDao().getAll().single().syncId)
        assertEquals(task.syncId, deleted.single().syncId)

        repo.insertTask(task) // undo
        assertTrue(db.syncTombstoneDao().getAll().isEmpty())
    }

    @Test
    fun completingRecurringTaskCreatesNextOccurrenceOnce() = runBlocking {
        val id = repo.insertTask(TaskEntity(title = "r", dueDateJalali = "1403/07/01", recurrence = TaskRecurrence.DAILY))
        val task = db.taskDao().getTaskById(id)!!
        val next = repo.setTaskCompleted(task, true)
        assertNotNull(next)
        assertEquals("1403/07/02", next!!.dueDateJalali)
        assertEquals(id, next.parentRecurringTaskId)

        // Un-complete and complete again: must not create a duplicate for the same date.
        repo.setTaskCompleted(db.taskDao().getTaskById(id)!!, false)
        assertNull(repo.setTaskCompleted(db.taskDao().getTaskById(id)!!, true))
        assertEquals(2, db.taskDao().getAllTasksSync().size)
    }

    @Test
    fun markCleanIsCompareAndSet() = runBlocking {
        val id = repo.insertTask(TaskEntity(title = "a", dueDateJalali = "1403/07/01"))
        val uploaded = db.taskDao().getTaskById(id)!!
        now = 2_000L
        repo.updateTask(uploaded.copy(title = "edited while uploading"))
        assertEquals(0, db.taskDao().markClean(uploaded.syncId, uploaded.updatedAt))
        assertTrue(db.taskDao().getTaskById(id)!!.isDirty)
    }

    @Test
    fun importRemapsSeriesAndDeduplicatesBySyncId() = runBlocking {
        val backup = listOf(
            TaskEntity(id = 50, title = "root", dueDateJalali = "1403/07/01", syncId = "s-root", recurrence = TaskRecurrence.WEEKLY),
            TaskEntity(id = 51, title = "child", dueDateJalali = "1403/07/08", syncId = "s-child", parentRecurringTaskId = 50)
        )
        assertEquals(2, repo.importTasks(backup, replaceExisting = false))
        assertEquals(2, repo.importTasks(backup, replaceExisting = false)) // re-import updates in place
        val rows = db.taskDao().getAllTasksSync()
        assertEquals(2, rows.size)
        val root = rows.first { it.syncId == "s-root" }
        assertEquals(root.id, rows.first { it.syncId == "s-child" }.parentRecurringTaskId)
    }

    @Test
    fun dailyNoteIsUpdatedInPlaceNotDuplicated() = runBlocking {
        repo.saveDailyNote("1403/07/01", "one")
        repo.saveDailyNote("1403/07/01", "two")
        val notes = db.noteDao().getAllNotesSync()
        assertEquals(1, notes.size)
        assertEquals("two", notes.single().content)

        repo.saveDailyNote("1403/07/01", "")
        assertTrue(db.noteDao().getAllNotesSync().isEmpty())
        assertFalse(db.syncTombstoneDao().getAll().isEmpty())
    }

    @Test
    fun updateNeverReplacesTheSyncIdentity() = runBlocking {
        val id = repo.insertTask(TaskEntity(title = "a", dueDateJalali = "1403/07/01", createdAt = 5L))
        val stored = db.taskDao().getTaskById(id)!!
        // A caller that rebuilt the entity from scratch: same row id, fresh sync id and createdAt.
        repo.updateTask(TaskEntity(id = id, title = "b", dueDateJalali = "1403/07/02"))
        val updated = db.taskDao().getTaskById(id)!!
        assertEquals("b", updated.title)
        assertEquals(stored.syncId, updated.syncId)
        assertEquals(5L, updated.createdAt)
        assertEquals(stored.syncId, saved.last().syncId)
    }

    @Test
    fun listsOrderPriorityByImportance() = runBlocking {
        listOf(TaskPriority.LOW, TaskPriority.HIGH, TaskPriority.MEDIUM, TaskPriority.URGENT).forEach {
            repo.insertTask(TaskEntity(title = it.name, dueDateJalali = "1403/07/01", priority = it))
        }
        val ordered = db.taskDao().getAllTasksSync().map { it.priority }
        assertEquals(listOf(TaskPriority.URGENT, TaskPriority.HIGH, TaskPriority.MEDIUM, TaskPriority.LOW), ordered)
    }

    @Test
    fun importNotesUpsertsBySyncIdAndReplaceTombstonesTheRest() = runBlocking {
        repo.saveNote(NoteEntity(syncId = "keep", dateJalali = "1403/07/01", content = "old"))
        repo.saveNote(NoteEntity(syncId = "drop", dateJalali = "1403/07/01", content = "x"))
        val imported = repo.importNotes(
            listOf(
                NoteEntity(syncId = "keep", dateJalali = "1403/07/01", content = "new"),
                NoteEntity(syncId = "fresh", dateJalali = "1403/07/02", content = "y")
            ),
            replaceExisting = true
        )
        assertEquals(2, imported)
        val notes = db.noteDao().getAllNotesSync().associateBy { it.syncId }
        assertEquals(setOf("keep", "fresh"), notes.keys)
        assertEquals("new", notes.getValue("keep").content)
        assertTrue(notes.values.all { it.isDirty })
        assertEquals(listOf("drop"), db.syncTombstoneDao().getAll().map { it.syncId })
    }
}
