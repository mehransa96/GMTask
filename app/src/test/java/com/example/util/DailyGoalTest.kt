package com.example.util

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class DailyGoalTest {
    private val zone = ZoneOffset.UTC
    private val today = JalaliDate(1405, 7, 13)
    private fun doneOn(daysAgo: Int, due: JalaliDate = today) = TaskEntity(
        title = "t", dueDateJalali = due.formatNumeric(false), isCompleted = true,
        completedTimestamp = (today.plusDays(-daysAgo).toLocalDate().toEpochDay() * 86_400L + 36_000L) * 1000L
    )

    @Test
    fun streakCountsDaysThatMetTheGoal() {
        // Two a day for the last three days (yesterday and the two before), one today.
        val tasks = (1..3).flatMap { listOf(doneOn(it), doneOn(it)) } + doneOn(0) + doneOn(5) + doneOn(5)
        val s = DailyGoal.status(tasks, today, goal = 2, periodDays = 7, zone = zone)
        assertEquals(1, s.doneToday)
        assertFalse(s.metToday)
        assertEquals(3, s.streak)
        assertEquals(4, s.daysMet)
        assertEquals(0.5f, s.progress)
        // Once today meets it, today joins the streak.
        assertEquals(4, DailyGoal.status(tasks + doneOn(0), today, 2, 7, zone).streak)
    }

    @Test
    fun goalIsClampedAndOpenTasksDoNotCount() {
        val tasks = listOf(doneOn(0), TaskEntity(title = "open", dueDateJalali = today.formatNumeric(false)))
        val s = DailyGoal.status(tasks, today, goal = 0, periodDays = 7, zone = zone)
        assertEquals(1, s.goal)
        assertTrue(s.metToday)
        assertEquals(1 to 2, DailyGoal.todayProgress(tasks, today))
    }
}
