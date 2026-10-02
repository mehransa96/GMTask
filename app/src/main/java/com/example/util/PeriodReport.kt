package com.example.util

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity

/**
 * The numbers behind the report screen, for the last [days] days ending today (shared by the
 * phone and Windows apps, so both show the same figures).
 */
object PeriodReport {

    data class Day(val date: JalaliDate, val done: Int, val total: Int)

    data class Report(
        val days: List<Day>,
        /** Tasks due in the period, and how many of them are done. */
        val planned: Int,
        val completed: Int,
        /** Completion rate in percent, or null when nothing was planned. */
        val rate: Int?,
        /** Change of [rate] against the period before, in percentage points (null when either is empty). */
        val rateChange: Int?,
        /** Days in a row, up to today, with at least one task done (today may still be empty). */
        val streak: Int,
        /** Open tasks whose day has passed (any date, not only this period). */
        val overdue: Int,
        /** Weekday with the most completed tasks in the period, or null when nothing was done. */
        val bestWeekday: String?
    )

    fun build(tasks: List<TaskEntity>, today: JalaliDate, days: Int): Report {
        val byDate = tasks.groupBy { it.dueDateJalali }
        fun day(date: JalaliDate): Day {
            val onDay = byDate[date.formatNumeric(false)].orEmpty()
            return Day(date, onDay.count { it.isCompleted }, onDay.size)
        }
        val period = (days - 1 downTo 0).map { day(today.plusDays(-it)) }
        val previous = (2 * days - 1 downTo days).map { day(today.plusDays(-it)) }

        val planned = period.sumOf { it.total }
        val completed = period.sumOf { it.done }
        val rate = rateOf(completed, planned)
        val previousRate = rateOf(previous.sumOf { it.done }, previous.sumOf { it.total })

        // Today counts once something is done; an empty today does not break yesterday's chain.
        var streak = 0
        var cursor = if (day(today).done > 0) today else today.plusDays(-1)
        while (day(cursor).done > 0) {
            streak++
            cursor = cursor.plusDays(-1)
        }

        val overdue = tasks.count { task ->
            !task.isCompleted && JalaliDate.parse(task.dueDateJalali)?.let { it < today } == true
        }
        val best = period.groupBy { it.date.dayOfWeek() }
            .mapValues { (_, list) -> list.sumOf { it.done } }
            .filterValues { it > 0 }
            .maxWithOrNull(compareBy<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key })
            ?.key?.let(JalaliCalendar::weekdayName)

        return Report(
            days = period,
            planned = planned,
            completed = completed,
            rate = rate,
            rateChange = if (rate != null && previousRate != null) rate - previousRate else null,
            streak = streak,
            overdue = overdue,
            bestWeekday = best
        )
    }

    /** Tasks due in the last [days] days ending today (what the period's breakdowns count). */
    fun tasksInPeriod(tasks: List<TaskEntity>, today: JalaliDate, days: Int): List<TaskEntity> {
        val first = today.plusDays(-(days - 1)).formatNumeric(false)
        val last = today.formatNumeric(false)
        // yyyy/MM/dd strings sort like dates.
        return tasks.filter { it.dueDateJalali in first..last }
    }

    private fun rateOf(done: Int, total: Int): Int? = if (total == 0) null else (done * 100) / total
}
