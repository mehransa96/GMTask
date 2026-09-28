package com.example.util

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence

/**
 * Utility class handling calculation of next recurrence dates and generation of repeated tasks.
 * Fully supports Persian Jalali calendar (days, leap years, month length variations).
 *
 * Created by Mehran Sabzali - GMTask
 */
object RecurringTaskHelper {

    /**
     * Calculates the next due date for a recurring task in Jalali calendar.
     */
    fun calculateNextDueDate(
        currentDateStr: String,
        recurrence: TaskRecurrence,
        interval: Int = 1,
        daysOfWeekStr: String? = null
    ): String {
        val currentDate = JalaliDate.parse(currentDateStr) ?: JalaliCalendar.now()
        val safeInterval = maxOf(1, interval)

        val nextDate: JalaliDate = when (recurrence) {
            TaskRecurrence.NONE -> currentDate

            TaskRecurrence.DAILY -> {
                currentDate.plusDays(safeInterval)
            }

            TaskRecurrence.WEEKLY -> {
                if (!daysOfWeekStr.isNullOrBlank()) {
                    val targetDays = daysOfWeekStr.split(",")
                        .mapNotNull { it.trim().toIntOrNull() }
                        .filter { it in 0..6 }
                        .sorted()

                    if (targetDays.isNotEmpty()) {
                        val currentDayOfWeek = JalaliCalendar.getDayOfWeek(currentDate.year, currentDate.month, currentDate.day)
                        // Find the next active day in the current week
                        val nextDayInSameWeek = targetDays.firstOrNull { it > currentDayOfWeek }

                        if (nextDayInSameWeek != null) {
                            val daysToAdd = nextDayInSameWeek - currentDayOfWeek
                            currentDate.plusDays(daysToAdd)
                        } else {
                            // Move to the first selected day of the next repetition week cycle
                            val firstDayOfTarget = targetDays.first()
                            val daysToEndOfWeek = (6 - currentDayOfWeek) + 1 // Jump to Saturday (0)
                            val weeksJump = (safeInterval - 1) * 7
                            val totalDays = daysToEndOfWeek + weeksJump + firstDayOfTarget
                            currentDate.plusDays(totalDays)
                        }
                    } else {
                        currentDate.plusDays(safeInterval * 7)
                    }
                } else {
                    currentDate.plusDays(safeInterval * 7)
                }
            }

            TaskRecurrence.MONTHLY -> {
                var newMonth = currentDate.month + safeInterval
                var newYear = currentDate.year
                while (newMonth > 12) {
                    newMonth -= 12
                    newYear += 1
                }
                val daysInNewMonth = JalaliCalendar.getDaysInMonth(newYear, newMonth)
                val newDay = minOf(currentDate.day, daysInNewMonth)
                JalaliDate(newYear, newMonth, newDay)
            }
        }

        return nextDate.formatNumeric(persianDigits = false)
    }

    /**
     * Checks whether the task is eligible to produce another occurrence.
     */
    fun shouldCreateNextOccurrence(task: TaskEntity, nextDueDateStr: String): Boolean {
        if (task.recurrence == TaskRecurrence.NONE) return false

        // Check if next date exceeds recurrenceEndDate
        if (!task.recurrenceEndDateJalali.isNullOrBlank()) {
            if (nextDueDateStr > task.recurrenceEndDateJalali) {
                return false
            }
        }

        // Check if max repeat count limit has been reached
        if (task.recurrenceCount != null && task.recurrenceCount > 0) {
            if (task.recurrenceCurrentIndex >= task.recurrenceCount) {
                return false
            }
        }

        return true
    }

    /**
     * Generates a new TaskEntity instance for the next repetition cycle.
     * Returns null if recurrence conditions are no longer met.
     */
    fun createNextOccurrence(task: TaskEntity): TaskEntity? {
        if (task.recurrence == TaskRecurrence.NONE) return null

        val nextDueDate = calculateNextDueDate(
            currentDateStr = task.dueDateJalali,
            recurrence = task.recurrence,
            interval = task.recurrenceInterval,
            daysOfWeekStr = task.recurrenceDaysOfWeek
        )

        if (!shouldCreateNextOccurrence(task, nextDueDate)) {
            return null
        }

        val rootParentId = task.parentRecurringTaskId ?: task.id

        return TaskEntity(
            id = 0L, // New Room record
            title = task.title,
            description = task.description,
            category = task.category,
            categoryColor = task.categoryColor,
            priority = task.priority,
            dueDateJalali = nextDueDate,
            dueTime = task.dueTime,
            isCompleted = false,
            completedTimestamp = null,
            hasAlarm = task.hasAlarm,
            recurrence = task.recurrence,
            recurrenceInterval = task.recurrenceInterval,
            recurrenceDaysOfWeek = task.recurrenceDaysOfWeek,
            recurrenceEndDateJalali = task.recurrenceEndDateJalali,
            recurrenceCount = task.recurrenceCount,
            recurrenceCurrentIndex = task.recurrenceCurrentIndex + 1,
            parentRecurringTaskId = rootParentId,
            createdAt = System.currentTimeMillis()
        )
    }
}
