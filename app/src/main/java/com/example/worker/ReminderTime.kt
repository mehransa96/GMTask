package com.example.worker

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import java.time.LocalTime
import java.time.ZoneId

/** Pure reminder-time calculation, kept free of Android types so it can be unit tested. */
object ReminderTime {
    /** Tasks with an alarm but no time are reminded at this local time on the due date. */
    val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)

    fun parseTime(value: String?): LocalTime? {
        if (value.isNullOrBlank()) return null
        val parts = com.example.calendar.PersianText.toLatinDigits(value.trim()).split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }

    /**
     * Epoch millis at which [task]'s reminder should fire in [zone], or null if the due date
     * is invalid. DST gaps/overlaps are resolved by [java.time.ZonedDateTime] rules.
     */
    fun triggerAtMillis(task: TaskEntity, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val date = JalaliDate.parse(task.dueDateJalali) ?: return null
        val time = parseTime(task.dueTime) ?: DEFAULT_TIME
        return date.toLocalDate().atTime(time).atZone(zone).toInstant().toEpochMilli()
    }
}
