package com.example.util

import com.example.calendar.withPersianDigits
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskActionsTest {
    private val today = JalaliDate(1405, 7, 10)
    private val original = TaskEntity(
        id = 42,
        title = "گزارش ماهانه",
        description = "- [x] جمع‌آوری داده\n- [ ] نوشتن متن",
        dueDateJalali = "1405/07/11",
        dueTime = "09:30",
        priority = TaskPriority.HIGH,
        isCompleted = true,
        completedTimestamp = 5L,
        recurrence = TaskRecurrence.WEEKLY,
        recurrenceCurrentIndex = 4,
        parentRecurringTaskId = 7,
        tags = "پروژه آلفا, فوری",
        isDirty = false
    )

    @Test
    fun duplicateIsANewOpenTaskWithTheSameDetails() {
        val copy = TaskActions.duplicate(original, now = 1000L)
        assertEquals(0L, copy.id)
        assertNotEquals(original.syncId, copy.syncId)
        assertEquals("گزارش ماهانه (کپی)", copy.title)
        assertFalse(copy.isCompleted)
        assertNull(copy.completedTimestamp)
        assertNull(copy.parentRecurringTaskId)
        assertEquals(1, copy.recurrenceCurrentIndex)
        assertTrue(copy.isDirty)
        assertEquals(1000L, copy.createdAt)
        assertEquals(original.description, copy.description)
        assertEquals(original.tags, copy.tags)
        assertEquals(original.dueTime, copy.dueTime)
        // Copying a copy does not stack suffixes.
        assertEquals("گزارش ماهانه (کپی)", TaskActions.duplicate(copy).title)
    }

    @Test
    fun shareTextIsReadable() {
        val text = TaskActions.shareText(original.copy(isCompleted = false), today)
        val lines = text.lines()
        assertEquals("📌 گزارش ماهانه", lines[0])
        assertTrue(text, lines[1].contains("(فردا)") && lines[1].contains("ساعت 09:30"))
        assertTrue(text, text.contains("#پروژه_آلفا #فوری"))
        assertTrue(text, text.contains("☑ جمع‌آوری داده"))
        assertTrue(text, text.contains("☐ نوشتن متن"))
        assertTrue(text, text.none { it in '۰'..'۹' })
        val persian = withPersianDigits { TaskActions.shareText(original.copy(isCompleted = false), today) }
        assertTrue(persian, persian.lines()[1].contains("ساعت ۰۹:۳۰"))
    }
}
