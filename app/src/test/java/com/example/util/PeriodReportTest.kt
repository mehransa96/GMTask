package com.example.util

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PeriodReportTest {
    private val today = JalaliDate(1405, 7, 8) // a Wednesday
    private fun t(daysAgo: Int, done: Boolean) =
        TaskEntity(title = "t", dueDateJalali = today.plusDays(-daysAgo).formatNumeric(false), isCompleted = done)

    @Test
    fun countsRateTrendAndOverdue() {
        val tasks = listOf(
            t(0, true), t(0, false), t(1, true), t(3, false), // this week: 2 of 4
            t(8, true), t(9, false), t(10, false), t(12, false), // week before: 1 of 4
            t(40, false), // overdue, outside both periods
            t(-2, false) // future: not overdue
        )
        val r = PeriodReport.build(tasks, today, 7)
        assertEquals(7, r.days.size)
        assertEquals(today, r.days.last().date)
        assertEquals(4, r.planned)
        assertEquals(2, r.completed)
        assertEquals(50, r.rate)
        assertEquals(25, r.rateChange)
        // Open tasks before today: 3, 9, 10, 12 and 40 days ago (today's open task is not overdue).
        assertEquals(5, r.overdue)
    }

    @Test
    fun streakCountsBackFromTodayOrYesterday() {
        val chain = listOf(t(1, true), t(2, true), t(3, true), t(5, true))
        assertEquals(3, PeriodReport.build(chain, today, 7).streak) // today still empty
        assertEquals(4, PeriodReport.build(chain + t(0, true), today, 7).streak)
        assertEquals(0, PeriodReport.build(listOf(t(2, true)), today, 7).streak)
    }

    @Test
    fun tasksInPeriodKeepsOnlyTheLastDays() {
        val tasks = listOf(t(0, true), t(6, false), t(7, false), t(-1, false))
        assertEquals(2, PeriodReport.tasksInPeriod(tasks, today, 7).size)
        assertEquals(3, PeriodReport.tasksInPeriod(tasks, today, 30).size)
    }

    @Test
    fun emptyPeriodHasNoRateAndNoBestDay() {
        val r = PeriodReport.build(emptyList(), today, 30)
        assertEquals(30, r.days.size)
        assertNull(r.rate)
        assertNull(r.rateChange)
        assertNull(r.bestWeekday)
    }

    @Test
    fun bestWeekdayIsTheOneWithMostCompletions() {
        // 1405/07/08 is a Wednesday: 2 done today, 1 done yesterday (Tuesday).
        val r = PeriodReport.build(listOf(t(0, true), t(0, true), t(1, true)), today, 7)
        assertEquals("چهارشنبه", r.bestWeekday)
    }
}
