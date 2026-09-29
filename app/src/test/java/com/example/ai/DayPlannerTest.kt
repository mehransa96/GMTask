package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayPlannerTest {
    private fun task(id: Long, priority: TaskPriority = TaskPriority.MEDIUM, time: String? = null, done: Boolean = false) =
        TaskEntity(id = id, title = "t$id", dueDateJalali = "1403/07/10", priority = priority, dueTime = time,
            isCompleted = done, createdAt = id)

    @Test
    fun neverDoubleBooksAnExistingTime() {
        // Previously the 09:00 slot was handed out again although task 1 already had it.
        val result = DayPlanner.assignOptimalTimes(listOf(task(1, time = "09:00"), task(2), task(3, TaskPriority.URGENT)))
        assertEquals("09:00", result[0].dueTime)
        assertEquals("10:30", result[2].dueTime) // urgent first, into the first free slot
        assertEquals("11:45", result[1].dueTime)
        assertEquals(result.mapNotNull { it.dueTime }.size, result.mapNotNull { it.dueTime }.toSet().size)
    }

    @Test
    fun keepsInputOrderLeavesCompletedAndPersianTimedTasksAlone() {
        val input = listOf(task(1, done = true), task(2, time = "۱۰:۳۰"), task(3, TaskPriority.LOW))
        val result = DayPlanner.assignOptimalTimes(input)
        assertEquals(listOf(1L, 2L, 3L), result.map { it.id })
        assertNull(result[0].dueTime)
        assertEquals("۱۰:۳۰", result[1].dueTime)
        assertEquals("09:00", result[2].dueTime)
    }

    @Test
    fun runsOutOfSlotsWithoutOverlapping() {
        val many = (1L..12L).map { task(it) }
        val result = DayPlanner.assignOptimalTimes(many)
        assertEquals(8, result.count { it.dueTime != null })
        assertTrue(result.drop(8).all { it.dueTime == null })
    }

    @Test
    fun scheduleDayUnderstandsPersianDigitTimes() {
        val blocks = DayPlanner.scheduleDay(listOf(task(1, time = "۱۸:۰۰"), task(2, time = "08:15"), task(3, TaskPriority.HIGH)))
        assertEquals(listOf(2L, 3L), blocks[0].tasks.map { it.id })
        assertEquals(listOf(1L), blocks[2].tasks.map { it.id })
    }

    @Test
    fun briefingUsesInjectedDateAndHour() {
        val today = JalaliDate(1403, 7, 10)
        val b = DayPlanner.executiveBriefing(
            allTasks = listOf(task(1).copy(dueDateJalali = "1403/07/01")),
            todayTasks = listOf(task(2, done = true), task(3, TaskPriority.URGENT)),
            today = today,
            hour = 8
        )
        assertTrue(b.greeting.startsWith("صبح بخیر"))
        assertEquals(1, b.completedCount)
        assertEquals(1, b.highPriorityCount)
        assertEquals(1, b.overdueCount)
    }
}
