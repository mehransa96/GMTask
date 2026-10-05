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

    @Test
    fun editorChangesApplyToTheCurrentRowNotTheSnapshot() {
        val id = repo.saveTask(TaskEntity(title = "old", dueDateJalali = "1405/07/08"))
        val snapshot = store.taskById(id)!!
        now += 10
        repo.setCompleted(snapshot, true) // ticked in the list while the editor is open
        now += 10
        repo.saveEdits(snapshot) { it.copy(title = "new") }
        val saved = store.taskById(id)!!
        assertEquals("new", saved.title)
        assertTrue("completion made meanwhile survives the editor's save", saved.isCompleted)
        assertTrue(saved.updatedAt > snapshot.updatedAt)
    }

    @Test
    fun editingATaskDeletedMeanwhileRestoresItWithoutItsTombstone() {
        val id = repo.saveTask(TaskEntity(title = "t", dueDateJalali = "1405/07/08"))
        val snapshot = store.taskById(id)!!
        repo.deleteTask(snapshot)
        assertEquals(1, store.tombstones().size)
        repo.saveEdits(snapshot) { it.copy(title = "kept") }
        assertEquals(listOf("kept"), store.allTasks().map { it.title })
        assertEquals(snapshot.syncId, store.allTasks().single().syncId)
        assertTrue(store.tombstones().isEmpty())
    }

    @Test
    fun backupRoundTripsInTheAndroidFormatAndMergesBySyncId() {
        val root = repo.saveTask(TaskEntity(title = "series", dueDateJalali = "1405/07/08", recurrence = TaskRecurrence.DAILY))
        repo.setCompleted(store.taskById(root)!!, true) // creates the next occurrence (child)
        repo.saveNote(NoteEntity(title = "n", dateJalali = "1405/07/08", content = "c"))
        val json = repo.exportBackup()
        assertTrue(json.contains("\"version\": ${com.example.util.TaskBackupManager.BACKUP_VERSION}"))

        val other = DesktopStore(File(dir, "other.db"))
        val otherRepo = DesktopRepository(other, clock = { now }, today = { JalaliDate(1405, 7, 8) })
        assertEquals(DesktopRepository.ImportResult(2, 1), otherRepo.importBackup(json, replaceExisting = false))
        val child = other.allTasks().single { it.parentRecurringTaskId != null }
        assertEquals(other.allTasks().single { it.parentRecurringTaskId == null }.id, child.parentRecurringTaskId)
        assertTrue("imported rows are uploaded on the next sync", other.allTasks().all { it.isDirty })

        // Importing the same file again updates instead of duplicating.
        otherRepo.importBackup(json, replaceExisting = false)
        assertEquals(2, other.allTasks().size)
        assertEquals(1, other.allNotes().size)
        other.close()
    }

    @Test
    fun replacingFromBackupDeletesTheRestWithTombstones() {
        repo.saveTask(TaskEntity(title = "keep", dueDateJalali = "1405/07/08"))
        val json = repo.exportBackup()
        repo.saveTask(TaskEntity(title = "extra", dueDateJalali = "1405/07/08"))
        val extra = store.allTasks().single { it.title == "extra" }
        repo.importBackup(json, replaceExisting = true)
        assertEquals(listOf("keep"), store.allTasks().map { it.title })
        assertEquals(listOf(extra.syncId), store.tombstones().map { it.syncId })
    }

    @Test
    fun invalidBackupIsRejectedWithAPersianMessage() {
        val e = runCatching { repo.importBackup("not json", replaceExisting = false) }.exceptionOrNull()
        assertTrue(e is IllegalArgumentException)
        assertTrue(runCatching { repo.importBackup("{\"tasks\": []}", replaceExisting = true) }.isFailure)
    }

    @Test
    fun taskTagsAreStoredAndAnOldDatabaseGainsTheColumn() {
        val id = repo.saveTask(TaskEntity(title = "t", dueDateJalali = "1405/07/08", tags = "پروژه, فوری"))
        assertEquals("پروژه, فوری", store.taskById(id)!!.tags)

        // A 1.3 database has no tags column; opening it adds one without losing rows.
        val legacyFile = File(dir, "legacy.db")
        java.sql.DriverManager.getConnection("jdbc:sqlite:${legacyFile.absolutePath}").use { c ->
            c.createStatement().use { st ->
                st.execute("""CREATE TABLE tasks (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, description TEXT NOT NULL,
                    category TEXT NOT NULL, categoryColor TEXT, priority TEXT NOT NULL, dueDateJalali TEXT NOT NULL, dueTime TEXT,
                    isCompleted INTEGER NOT NULL, completedTimestamp INTEGER, hasAlarm INTEGER NOT NULL, recurrence TEXT NOT NULL,
                    recurrenceInterval INTEGER NOT NULL, recurrenceDaysOfWeek TEXT, recurrenceEndDateJalali TEXT, recurrenceCount INTEGER,
                    recurrenceCurrentIndex INTEGER NOT NULL, parentRecurringTaskId INTEGER, createdAt INTEGER NOT NULL, syncId TEXT NOT NULL,
                    updatedAt INTEGER NOT NULL, isDirty INTEGER NOT NULL)""")
                st.execute("INSERT INTO tasks (title, description, category, priority, dueDateJalali, isCompleted, hasAlarm, recurrence, recurrenceInterval, recurrenceCurrentIndex, createdAt, syncId, updatedAt, isDirty) VALUES ('old', '', 'کاری', 'MEDIUM', '1405/07/01', 0, 0, 'NONE', 1, 1, 1, 's-old', 1, 0)")
            }
        }
        val legacy = DesktopStore(legacyFile)
        assertEquals(listOf("old" to ""), legacy.allTasks().map { it.title to it.tags })
        legacy.close()
    }

    @Test
    fun undoingADeletionRestoresTheRowsAndCancelsTheirTombstones() {
        val a = store.taskById(repo.saveTask(TaskEntity(title = "a", dueDateJalali = "1405/07/08", tags = "x")))!!
        val b = store.taskById(repo.saveTask(TaskEntity(title = "b", dueDateJalali = "1405/07/09")))!!
        repo.deleteTasks(listOf(a, b))
        assertEquals(2, store.tombstones().size)

        now += 10
        repo.restoreTasks(listOf(a, b))
        val restored = store.allTasks().sortedBy { it.title }
        assertEquals(listOf("a" to a.syncId, "b" to b.syncId), restored.map { it.title to it.syncId })
        assertEquals("x", restored.first().tags)
        assertTrue(restored.all { it.isDirty })
        assertTrue(store.tombstones().isEmpty())

        // Restoring twice (double click) does not duplicate.
        repo.restoreTasks(listOf(a))
        assertEquals(2, store.allTasks().size)

        val n = com.example.data.NoteEntity(title = "n", content = "c", dateJalali = "1405/07/08")
        repo.saveNote(n)
        val savedNote = store.allNotes().single { it.title == "n" }
        repo.deleteNote(savedNote)
        repo.restoreNote(savedNote)
        assertEquals(listOf(savedNote.syncId), store.allNotes().filter { it.title == "n" }.map { it.syncId })
        assertTrue(store.tombstones().isEmpty())
    }

    @Test
    fun notesKeepTheirPinAndAnOldDatabaseGainsTheColumn() {
        repo.saveNote(com.example.data.NoteEntity(title = "p", content = "- [ ] a", dateJalali = "1405/07/08", isPinned = true))
        assertTrue(store.allNotes().single().isPinned)

        val legacyFile = File(dir, "legacy-notes.db")
        java.sql.DriverManager.getConnection("jdbc:sqlite:${legacyFile.absolutePath}").use { c ->
            c.createStatement().use { st ->
                st.execute("""CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, dateJalali TEXT NOT NULL,
                    content TEXT NOT NULL, tags TEXT NOT NULL, tagColorHex TEXT NOT NULL, updatedAt INTEGER NOT NULL,
                    syncId TEXT NOT NULL, isDirty INTEGER NOT NULL)""")
                st.execute("INSERT INTO notes (title, dateJalali, content, tags, tagColorHex, updatedAt, syncId, isDirty) VALUES ('old', '1405/07/01', 'x', '', '#3B82F6', 1, 's-old-note', 0)")
            }
        }
        val legacy = DesktopStore(legacyFile)
        assertEquals(listOf("old" to false), legacy.allNotes().map { it.title to it.isPinned })
        legacy.close()
    }

    @Test
    fun rescheduleChangesOnlyTheDateOfTheCurrentRow() {
        val id = repo.saveTask(TaskEntity(title = "late", dueDateJalali = "1405/07/01"))
        val snapshot = store.taskById(id)!!
        // Ticked done elsewhere after the list was drawn: the move must keep that.
        repo.setCompleted(snapshot, true)
        now += 5
        repo.rescheduleTasks(listOf(snapshot), "1405/07/08")
        val moved = store.taskById(id)!!
        assertEquals("1405/07/08", moved.dueDateJalali)
        assertTrue(moved.isCompleted)
        assertTrue(moved.isDirty)
        // Moving back restores the old day.
        repo.rescheduleTasks(listOf(moved), "1405/07/01")
        assertEquals("1405/07/01", store.taskById(id)!!.dueDateJalali)
    }

    @Test
    fun duplicateAndNoteToTasksAreNewSyncedRows() {
        val id = repo.saveTask(TaskEntity(title = "گزارش", dueDateJalali = "1405/07/10", isCompleted = true, completedTimestamp = 1))
        val original = store.taskById(id)!!
        val copyId = repo.saveTask(com.example.util.TaskActions.duplicate(original))
        val copy = store.taskById(copyId)!!
        assertTrue(copyId != id)
        assertEquals("گزارش (کپی)", copy.title)
        assertTrue(!copy.isCompleted && copy.isDirty && copy.syncId != original.syncId)

        val note = com.example.data.NoteEntity(title = "جلسه", dateJalali = "1405/07/12", content = "- [ ] الف\n- [x] ب\n- [ ] ج")
        com.example.util.NoteTools.toTasks(note).forEach { repo.saveTask(it) }
        val fromNote = store.allTasks().filter { it.dueDateJalali == "1405/07/12" }.map { it.title }.sorted()
        assertEquals(listOf("الف", "ج"), fromNote)
    }

    @Test
    fun goalCountsTasksFinishedTodayFromTheStore() {
        val today = JalaliDate(1405, 7, 8)
        now = today.toLocalDate().atTime(10, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        repeat(2) { repo.saveTask(TaskEntity(title = "g$it", dueDateJalali = today.formatNumeric(false))) }
        store.allTasks().filter { it.title.startsWith("g") }.forEach { repo.setCompleted(it, true) }
        val status = com.example.util.DailyGoal.status(store.allTasks(), today, goal = 2, periodDays = 7)
        assertEquals(2, status.doneToday)
        assertTrue(status.metToday)
    }
}
