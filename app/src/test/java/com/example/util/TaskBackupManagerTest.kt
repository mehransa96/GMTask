package com.example.util

import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskBackupManagerTest {

    @Test
    fun exportThenImportRoundTrips() {
        val tasks = listOf(
            TaskEntity(id = 1, title = "ریشه", dueDateJalali = "1404/01/01", recurrence = TaskRecurrence.WEEKLY,
                recurrenceDaysOfWeek = "0,3", syncId = "root", createdAt = 5, updatedAt = 9, isDirty = false),
            TaskEntity(id = 2, title = "فرزند", dueDateJalali = "1404/01/08", parentRecurringTaskId = 1,
                priority = TaskPriority.URGENT, dueTime = "08:15", hasAlarm = true, syncId = "child",
                createdAt = 6, updatedAt = 10, isDirty = false)
        )
        val parsed = TaskBackupManager.parseTasksFromJson(TaskBackupManager.exportTasksToJson(tasks))
        // isDirty is local sync state and intentionally not part of the backup.
        assertEquals(tasks.map { it.copy(isDirty = true) }, parsed)
    }

    @Test
    fun importsVersion2FilesAndBareArrays() {
        val v2 = """{"version":2,"tasks":[{"id":7,"title":"قدیمی","dueDateJalali":"۱۴۰۳/۰۷/۰۱","priority":"HIGH","createdAt":100}]}"""
        val t = TaskBackupManager.parseTasksFromJson(v2).single()
        assertEquals("1403/07/01", t.dueDateJalali) // Persian digits normalised
        assertEquals(TaskPriority.HIGH, t.priority)
        assertEquals(100L, t.updatedAt)
        assertTrue(t.syncId.isNotBlank())

        val bare = """[{"title":"a","dueDateJalali":"1403/01/01"}]"""
        assertEquals(1, TaskBackupManager.parseTasksFromJson(bare).size)
    }

    @Test
    fun skipsMalformedEntriesAndDefaultsUnknownValues() {
        val json = """{"tasks":[1, null, {"title":"  "}, {"title":"ok","dueDateJalali":"1403/01/01",
            "priority":"???","recurrence":"YEARLY","recurrenceInterval":0,"dueTime":null}]}"""
        val t = TaskBackupManager.parseTasksFromJson(json).single()
        assertEquals(TaskPriority.MEDIUM, t.priority)
        assertEquals(TaskRecurrence.NONE, t.recurrence)
        assertEquals(1, t.recurrenceInterval)
        assertNull(t.dueTime)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonJson() {
        TaskBackupManager.parseTasksFromJson("not json")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTruncatedJson() {
        TaskBackupManager.parseTasksFromJson("""{"tasks":[{"title":"a"""")
    }

    @Test
    fun v4RoundTripsNotes() {
        val notes = listOf(
            com.example.data.NoteEntity(
                syncId = "n1", title = "ایده", dateJalali = "1403/07/05", content = "متن",
                tags = "کاری", tagColorHex = "#10B981", updatedAt = 77L
            )
        )
        val json = TaskBackupManager.exportTasksToJson(emptyList(), 1L, notes)
        val backup = TaskBackupManager.parseBackup(json)
        assertEquals(true, backup.hasNotesSection)
        assertEquals(emptyList<com.example.data.TaskEntity>(), backup.tasks)
        val n = backup.notes.single()
        assertEquals(notes.single().copy(id = 0, isDirty = true), n)
    }

    @Test
    fun v3FilesHaveNoNotesSectionSoLocalNotesAreLeftAlone() {
        val v3 = """{"version":3,"tasks":[{"title":"a","dueDateJalali":"1403/07/01"}]}"""
        val backup = TaskBackupManager.parseBackup(v3)
        assertEquals(false, backup.hasNotesSection)
        assertEquals(1, backup.tasks.size)
        assertEquals(false, TaskBackupManager.parseBackup("""[{"title":"a"}]""").hasNotesSection)
    }

    @Test
    fun emptyNotesAreSkippedAndDatesNormalised() {
        val json = """{"tasks":[],"notes":[{"title":" ","content":""},{"content":"x","dateJalali":"۱۴۰۳/۷/۵"}]}"""
        val note = TaskBackupManager.parseBackup(json).notes.single()
        assertEquals("1403/07/05", note.dateJalali)
        assertEquals("#3B82F6", note.tagColorHex)
    }

    @Test
    fun boundedReadStopsAtTheLimit() {
        val data = ByteArray(10_000) { 1 }
        assertEquals(10_000, BoundedRead.readAtMost(data.inputStream(), 10_000)!!.size)
        assertEquals(null, BoundedRead.readAtMost(data.inputStream(), 9_999))
        assertEquals(0, BoundedRead.readAtMost(ByteArray(0).inputStream(), 1)!!.size)
    }

    @Test
    fun imageSampleSizeKeepsLongSideAtLeastTheTarget() {
        assertEquals(1, ImageSampling.sampleSize(1000, 800, 2048))
        assertEquals(1, ImageSampling.sampleSize(4095, 100, 2048))
        assertEquals(2, ImageSampling.sampleSize(4096, 3072, 2048))
        assertEquals(2, ImageSampling.sampleSize(8160, 6120, 2048))
        assertEquals(4, ImageSampling.sampleSize(8192, 6144, 2048))
        assertEquals(1, ImageSampling.sampleSize(-1, -1, 2048))
    }
}
