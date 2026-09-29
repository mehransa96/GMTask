package com.example.util

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringTaskHelperTest {

    private fun next(date: String, rec: TaskRecurrence, interval: Int = 1, days: String? = null, anchor: Int? = null) =
        RecurringTaskHelper.calculateNextDueDate(date, rec, interval, days, anchor)

    @Test
    fun dailyCrossesMonthAndYearBoundaries() {
        assertEquals("1403/07/01", next("1403/06/31", TaskRecurrence.DAILY))
        assertEquals("1404/01/01", next("1403/12/30", TaskRecurrence.DAILY))
        assertEquals("1403/12/30", next("1403/12/29", TaskRecurrence.DAILY))
        assertEquals("1403/01/01", next("1402/12/29", TaskRecurrence.DAILY))
        assertEquals("1403/07/13", next("1403/07/10", TaskRecurrence.DAILY, interval = 3))
    }

    @Test
    fun monthlyClampsAndReturnsToAnchorDay() {
        assertEquals("1403/07/30", next("1403/06/31", TaskRecurrence.MONTHLY))
        assertEquals("1403/07/30", next("1403/01/31", TaskRecurrence.MONTHLY, interval = 6))
        // Without anchor the day would stay clamped at 30; with anchor it returns to 31.
        assertEquals("1404/01/31", next("1403/12/30", TaskRecurrence.MONTHLY, anchor = 31))
        assertEquals("1404/12/29", next("1404/11/30", TaskRecurrence.MONTHLY, anchor = 30))
        assertEquals("1404/01/15", next("1403/12/15", TaskRecurrence.MONTHLY))
    }

    @Test
    fun weeklyWithoutDaysAddsWholeWeeks() {
        assertEquals("1403/07/17", next("1403/07/10", TaskRecurrence.WEEKLY))
        assertEquals("1403/07/24", next("1403/07/10", TaskRecurrence.WEEKLY, interval = 2))
    }

    @Test
    fun weeklyWithSelectedDays() {
        // 1403/07/07 is Saturday (0). Selected: Saturday(0), Monday(2), Wednesday(4)
        assertEquals(0, JalaliDate(1403, 7, 7).dayOfWeek())
        assertEquals("1403/07/09", next("1403/07/07", TaskRecurrence.WEEKLY, days = "0,2,4"))
        assertEquals("1403/07/11", next("1403/07/09", TaskRecurrence.WEEKLY, days = "4,2,0"))
        // After the last selected day, wrap to the first selected day of next week.
        assertEquals("1403/07/14", next("1403/07/11", TaskRecurrence.WEEKLY, days = "0,2,4"))
        // Every 2 weeks: skip one full week.
        assertEquals("1403/07/21", next("1403/07/11", TaskRecurrence.WEEKLY, interval = 2, days = "0,2,4"))
        // Garbage entries are ignored.
        assertEquals("1403/07/09", next("1403/07/07", TaskRecurrence.WEEKLY, days = "x,2,9"))
    }

    @Test
    fun countLimitStopsSeries() {
        val today = JalaliDate(1403, 7, 1)
        val base = TaskEntity(id = 10, title = "t", dueDateJalali = "1403/07/10",
            recurrence = TaskRecurrence.DAILY, recurrenceCount = 3, recurrenceCurrentIndex = 1)
        val n1 = RecurringTaskHelper.createNextOccurrence(base, today)!!
        assertEquals(2, n1.recurrenceCurrentIndex)
        assertEquals(10L, n1.parentRecurringTaskId)
        assertEquals(0L, n1.id)
        assertNotEquals(base.syncId, n1.syncId)
        assertTrue(n1.isDirty)
        val n2 = RecurringTaskHelper.createNextOccurrence(n1.copy(id = 11), today)!!
        assertEquals(10L, n2.parentRecurringTaskId)
        assertNull(RecurringTaskHelper.createNextOccurrence(n2.copy(id = 12), today))
    }

    @Test
    fun endDateIsInclusiveAndComparedAsDates() {
        val base = TaskEntity(id = 1, title = "t", dueDateJalali = "1403/07/28",
            recurrence = TaskRecurrence.DAILY, recurrenceInterval = 2,
            recurrenceEndDateJalali = "۱۴۰۳/۰۷/۳۰") // Persian digits must still work
        val n = RecurringTaskHelper.createNextOccurrence(base, JalaliDate(1403, 7, 1))
        assertNotNull(n)
        assertEquals("1403/07/30", n!!.dueDateJalali)
        assertNull(RecurringTaskHelper.createNextOccurrence(n.copy(id = 2), JalaliDate(1403, 7, 1)))
    }

    @Test
    fun overdueSeriesCatchesUpToToday() {
        val base = TaskEntity(id = 1, title = "t", dueDateJalali = "1403/07/01", recurrence = TaskRecurrence.DAILY)
        val n = RecurringTaskHelper.createNextOccurrence(base, today = JalaliDate(1403, 7, 20))!!
        assertEquals("1403/07/20", n.dueDateJalali)
        assertEquals(2, n.recurrenceCurrentIndex)
    }

    @Test
    fun nonRecurringProducesNothing() {
        val base = TaskEntity(id = 1, title = "t", dueDateJalali = "1403/07/01")
        assertNull(RecurringTaskHelper.createNextOccurrence(base, JalaliDate(1403, 7, 1)))
    }
}
