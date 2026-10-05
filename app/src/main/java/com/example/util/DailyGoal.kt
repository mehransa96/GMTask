package com.example.util

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import java.time.Instant
import java.time.ZoneId

/**
 * A daily target of finished tasks (set in the report), counted by the day a task was ticked off,
 * whatever its due date. Shared by the phone and Windows apps.
 */
object DailyGoal {

    const val DEFAULT = 3
    val RANGE = 1..20

    data class Status(
        val goal: Int,
        /** Tasks ticked off today. */
        val doneToday: Int,
        /** Days in a row, up to today, that met the goal (today counts once it is met). */
        val streak: Int,
        /** Days of the last [periodDays] that met the goal. */
        val daysMet: Int,
        val periodDays: Int
    ) {
        val metToday: Boolean get() = doneToday >= goal
        val progress: Float get() = (doneToday.toFloat() / goal).coerceIn(0f, 1f)
    }

    /** Finished tasks per day of completion. */
    fun completedPerDay(tasks: List<TaskEntity>, zone: ZoneId = ZoneId.systemDefault()): Map<JalaliDate, Int> =
        tasks.mapNotNull { task ->
            task.completedTimestamp?.takeIf { task.isCompleted }?.let {
                JalaliCalendar.fromLocalDate(Instant.ofEpochMilli(it).atZone(zone).toLocalDate())
            }
        }.groupingBy { it }.eachCount()

    fun status(tasks: List<TaskEntity>, today: JalaliDate, goal: Int, periodDays: Int, zone: ZoneId = ZoneId.systemDefault()): Status {
        val target = goal.coerceIn(RANGE)
        val perDay = completedPerDay(tasks, zone)
        fun met(day: JalaliDate) = (perDay[day] ?: 0) >= target
        var streak = 0
        var cursor = if (met(today)) today else today.plusDays(-1)
        while (met(cursor)) {
            streak++
            cursor = cursor.plusDays(-1)
        }
        val daysMet = (0 until periodDays).count { met(today.plusDays(-it)) }
        return Status(target, perDay[today] ?: 0, streak, daysMet, periodDays)
    }

    /** Tasks due today: (done, total). */
    fun todayProgress(tasks: List<TaskEntity>, today: JalaliDate): Pair<Int, Int> {
        val key = today.formatNumeric(false)
        val due = tasks.filter { it.dueDateJalali == key }
        return due.count { it.isCompleted } to due.size
    }
}
