package com.example.ui.components

import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskFormTest {
    private val fields = TaskFormFields(title = "  گزارش  ", category = "کاری", dueDateJalali = "1403/07/10")

    @Test
    fun editingKeepsIdentityAndStateTheFormDoesNotShow() {
        val original = TaskEntity(
            id = 42, title = "old", dueDateJalali = "1403/07/01", syncId = "sync-1", createdAt = 7L,
            updatedAt = 9L, isCompleted = true, completedTimestamp = 8L, recurrenceCount = 5,
            recurrenceCurrentIndex = 3, parentRecurringTaskId = 40
        )
        val saved = TaskForm.build(original, fields.copy(priority = TaskPriority.HIGH, dueTimeInput = "۹:۵"))
        assertEquals(42L, saved.id)
        assertEquals("sync-1", saved.syncId)
        assertEquals(7L, saved.createdAt)
        assertEquals(9L, saved.updatedAt)
        assertTrue(saved.isCompleted)
        assertEquals(8L, saved.completedTimestamp)
        assertEquals(5, saved.recurrenceCount)
        assertEquals(3, saved.recurrenceCurrentIndex)
        assertEquals(40L, saved.parentRecurringTaskId)
        assertEquals("گزارش", saved.title)
        assertEquals(TaskPriority.HIGH, saved.priority)
        assertEquals("09:05", saved.dueTime)
        assertEquals("1403/07/10", saved.dueDateJalali)
    }

    @Test
    fun newTaskGetsFreshIdentity() {
        val a = TaskForm.build(null, fields)
        val b = TaskForm.build(null, fields)
        assertEquals(0L, a.id)
        assertTrue(a.syncId.isNotBlank() && a.syncId != b.syncId)
        assertNull(a.dueTime)
    }

    @Test
    fun recurrenceDetailsOnlyWhenRecurring() {
        val weekly = TaskForm.build(
            null,
            fields.copy(
                recurrence = TaskRecurrence.WEEKLY, recurrenceInterval = 0, daysOfWeek = setOf(4, 0, 2),
                hasEndDate = true, recurrenceEndDateJalali = "1403/08/01"
            )
        )
        assertEquals("0,2,4", weekly.recurrenceDaysOfWeek)
        assertEquals(1, weekly.recurrenceInterval)
        assertEquals("1403/08/01", weekly.recurrenceEndDateJalali)

        val none = TaskForm.build(
            null,
            fields.copy(recurrenceInterval = 3, daysOfWeek = setOf(1), hasEndDate = true, recurrenceEndDateJalali = "1403/08/01")
        )
        assertEquals(1, none.recurrenceInterval)
        assertNull(none.recurrenceDaysOfWeek)
        assertNull(none.recurrenceEndDateJalali)
    }

    @Test
    fun validation() {
        assertNull(TaskForm.validate(fields))
        assertEquals(TaskFormError.BLANK_TITLE, TaskForm.validate(fields.copy(title = "  ")))
        assertEquals(TaskFormError.INVALID_TIME, TaskForm.validate(fields.copy(dueTimeInput = "25:00")))
        assertNull(TaskForm.validate(fields.copy(dueTimeInput = "")))
        val recurring = fields.copy(recurrence = TaskRecurrence.DAILY, hasEndDate = true)
        assertEquals(TaskFormError.END_BEFORE_DUE, TaskForm.validate(recurring.copy(recurrenceEndDateJalali = "1403/07/09")))
        assertNull(TaskForm.validate(recurring.copy(recurrenceEndDateJalali = "1403/07/10")))
        // An end date only matters for a recurring task that has one.
        assertNull(TaskForm.validate(fields.copy(hasEndDate = true, recurrenceEndDateJalali = "1400/01/01")))
        assertNull(TaskForm.validate(recurring.copy(hasEndDate = false, recurrenceEndDateJalali = "1400/01/01")))
    }
}
