package com.example.util

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence

/**
 * Calculates recurrence dates and builds the next occurrence of a recurring task.
 * All date math is done in the Jalali calendar through [JalaliDate], never on strings.
 */
object RecurringTaskHelper {

    /** Hard stop for catch-up loops so corrupt data can never spin forever. */
    private const val MAX_CATCH_UP_STEPS = 5_000

    /**
     * Parses the comma separated day-of-week list (Saturday = 0 … Friday = 6).
     * Invalid entries are ignored; the result is sorted and de-duplicated.
     */
    fun parseDaysOfWeek(daysOfWeekStr: String?): List<Int> =
        daysOfWeekStr.orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..6 }
            .distinct()
            .sorted()

    /**
     * Next due date strictly after [current].
     *
     * @param anchorDayOfMonth for monthly recurrence, the day the series was originally created
     * on. Without it a task on the 31st would drift to the 30th forever after passing through
     * Mehr; with it, it returns to the 31st in Farvardin–Shahrivar.
     */
    fun nextDate(
        current: JalaliDate,
        recurrence: TaskRecurrence,
        interval: Int = 1,
        daysOfWeek: List<Int> = emptyList(),
        anchorDayOfMonth: Int? = null
    ): JalaliDate {
        val safeInterval = maxOf(1, interval)
        return when (recurrence) {
            TaskRecurrence.NONE -> current
            TaskRecurrence.DAILY -> current.plusDays(safeInterval)
            TaskRecurrence.WEEKLY -> nextWeeklyDate(current, safeInterval, daysOfWeek)
            TaskRecurrence.MONTHLY -> {
                val moved = current.plusMonths(safeInterval)
                val anchor = anchorDayOfMonth ?: current.day
                val day = minOf(anchor, JalaliCalendar.getDaysInMonth(moved.year, moved.month))
                JalaliDate(moved.year, moved.month, day)
            }
        }
    }

    private fun nextWeeklyDate(current: JalaliDate, interval: Int, targetDays: List<Int>): JalaliDate {
        if (targetDays.isEmpty()) return current.plusDays(interval * 7)
        val currentDow = current.dayOfWeek()
        val laterThisWeek = targetDays.firstOrNull { it > currentDow }
        if (laterThisWeek != null) return current.plusDays(laterThisWeek - currentDow)
        // Jump to the start (Saturday) of the next active week, then to its first selected day.
        val daysToNextSaturday = 7 - currentDow
        val skippedWeeks = (interval - 1) * 7
        return current.plusDays(daysToNextSaturday + skippedWeeks + targetDays.first())
    }

    /**
     * String-based wrapper kept for existing callers. Unparseable input falls back to today,
     * matching the previous behaviour.
     */
    fun calculateNextDueDate(
        currentDateStr: String,
        recurrence: TaskRecurrence,
        interval: Int = 1,
        daysOfWeekStr: String? = null,
        anchorDayOfMonth: Int? = null
    ): String {
        val current = JalaliDate.parse(currentDateStr) ?: JalaliCalendar.now()
        return nextDate(current, recurrence, interval, parseDaysOfWeek(daysOfWeekStr), anchorDayOfMonth)
            .formatNumeric(persianDigits = false)
    }

    /** True if [task] may produce an occurrence on [nextDueDateStr] (end date / count limits). */
    fun shouldCreateNextOccurrence(task: TaskEntity, nextDueDateStr: String): Boolean {
        if (task.recurrence == TaskRecurrence.NONE) return false
        val endDate = JalaliDate.parse(task.recurrenceEndDateJalali)
        val next = JalaliDate.parse(nextDueDateStr) ?: return false
        if (endDate != null && next > endDate) return false
        val count = task.recurrenceCount
        if (count != null && count > 0 && task.recurrenceCurrentIndex >= count) return false
        return true
    }

    /**
     * Builds the next occurrence of [task], or null when the series has ended.
     *
     * If the completed occurrence was overdue, the series catches up to the first date on or
     * after [today] instead of creating an occurrence that is already overdue. Skipped dates do
     * not consume the repeat count, since they never became tasks.
     */
    fun createNextOccurrence(
        task: TaskEntity,
        today: JalaliDate? = null,
        anchorDayOfMonth: Int? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): TaskEntity? {
        if (task.recurrence == TaskRecurrence.NONE) return null
        val current = JalaliDate.parse(task.dueDateJalali) ?: today ?: JalaliCalendar.now()
        val days = parseDaysOfWeek(task.recurrenceDaysOfWeek)

        var next = nextDate(current, task.recurrence, task.recurrenceInterval, days, anchorDayOfMonth)
        if (today != null) {
            var steps = 0
            while (next < today && steps < MAX_CATCH_UP_STEPS) {
                next = nextDate(next, task.recurrence, task.recurrenceInterval, days, anchorDayOfMonth)
                steps++
            }
        }
        val nextStr = next.formatNumeric(persianDigits = false)
        if (!shouldCreateNextOccurrence(task, nextStr)) return null

        return task.copy(
            id = 0L,
            syncId = TaskEntity.newSyncId(),
            dueDateJalali = nextStr,
            isCompleted = false,
            completedTimestamp = null,
            recurrenceCurrentIndex = task.recurrenceCurrentIndex + 1,
            parentRecurringTaskId = task.parentRecurringTaskId ?: task.id,
            createdAt = nowMillis,
            updatedAt = nowMillis,
            isDirty = true
        )
    }
}
