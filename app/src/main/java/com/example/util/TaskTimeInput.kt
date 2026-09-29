package com.example.util

import com.example.calendar.PersianText

/**
 * Parses a task time typed by the user into the stored `HH:mm` form.
 *
 * Accepts Persian/Arabic or ASCII digits, `:` `.` `٫` `/` as separators and one-digit hours or
 * minutes ("۹:۵" → "09:05"). Anything else is rejected instead of being stored verbatim: the
 * edit dialog used to save any text, which broke time sorting and silently moved reminders to
 * the default hour.
 */
object TaskTimeInput {
    sealed interface Result {
        /** No time: the task is for the whole day. */
        data object Empty : Result
        data class Valid(val hhmm: String) : Result
        data object Invalid : Result
    }

    private val PATTERN = Regex("""^(\d{1,2})\s*[:.٫/]\s*(\d{1,2})$""")

    fun parse(raw: String?): Result {
        val text = PersianText.toLatinDigits(raw.orEmpty()).trim()
        if (text.isEmpty()) return Result.Empty
        val match = PATTERN.matchEntire(text) ?: return Result.Invalid
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        if (hour !in 0..23 || minute !in 0..59) return Result.Invalid
        return Result.Valid("%02d:%02d".format(java.util.Locale.ROOT, hour, minute))
    }
}
