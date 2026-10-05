package com.example.util

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaTest {
    private val today = JalaliDate(1405, 7, 10)
    private fun t(id: Long, offset: Int, time: String? = null, done: Boolean = false, p: TaskPriority = TaskPriority.MEDIUM) =
        TaskEntity(id = id, title = "t$id", dueDateJalali = today.plusDays(offset).formatNumeric(false), dueTime = time, isCompleted = done, priority = p)

    @Test
    fun listsTodayAndBusyDaysInOrder() {
        val tasks = listOf(
            t(1, 2, "14:00"), t(2, 2, "09:00"), t(3, 2, done = true), t(4, 2, p = TaskPriority.URGENT), t(5, 2),
            t(6, 30), t(7, -1)
        )
        val days = Agenda.build(tasks, today, 14)
        assertEquals(today, days.first().date)
        assertTrue(days.first().tasks.isEmpty())
        val busy = days.first { it.date == today.plusDays(2) }
        assertEquals(listOf(2L, 1L, 4L, 5L, 3L), busy.tasks.map { it.id })
        // Outside the window: neither yesterday nor a month later.
        assertTrue(days.none { it.date == today.plusDays(30) || it.date == today.plusDays(-1) })
        // Empty days are skipped unless they are holidays.
        assertTrue(days.all { it.date == today || it.tasks.isNotEmpty() || it.holiday != null })
    }

    @Test
    fun holidaysAppearWithoutTasks() {
        // 22 Aban 1405 is an official holiday, 42 days after 10 Mehr.
        val days = Agenda.build(emptyList(), today, 60)
        assertTrue(days.any { it.date == JalaliDate(1405, 8, 22) && it.holiday != null })
    }

    @Test
    fun monthSummaryCountsTheMonthOnly() {
        val tasks = listOf(t(1, 0, done = true), t(2, 0), t(3, 0), t(4, 5, done = true), t(5, 25))
        val s = Agenda.monthSummary(tasks, 1405, 7)
        assertEquals(4, s.total)
        assertEquals(2, s.done)
        assertEquals(2, s.open)
        assertEquals(today, s.busiestDay)
        assertNull(Agenda.monthSummary(listOf(t(1, 0)), 1405, 7).busiestDay)
    }

    @Test
    fun dayLabels() {
        assertEquals("امروز", Agenda.dayLabelFa(today, today))
        assertEquals("فردا", Agenda.dayLabelFa(today.plusDays(1), today))
    }

    @Test
    fun yearHolidaysAreOfficialAndInOrder() {
        val list = Agenda.yearHolidays(1405)
        assertTrue(list.size >= 20)
        assertEquals(list.map { it.date }, list.map { it.date }.sorted())
        assertTrue(list.any { it.date == JalaliDate(1405, 1, 1) })
        assertTrue(list.any { it.date == JalaliDate(1405, 8, 22) })
    }
}
