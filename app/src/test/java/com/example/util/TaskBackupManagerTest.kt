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
}
