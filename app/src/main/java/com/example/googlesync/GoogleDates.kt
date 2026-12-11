package com.example.googlesync

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

/** Conversions between GMTask's Jalali dates and the RFC 3339 times Google APIs use. */
object GoogleDates {

    /** `1403/07/01` → `2024-09-22`, or null when the Jalali date is malformed or impossible. */
    fun jalaliToIsoDate(jalali: String?): String? = JalaliDate.parse(jalali)?.toLocalDate()?.toString()

    /** `2024-09-22` (optionally followed by a time, as Google sends it) → `1403/07/01`. */
    fun isoDateToJalali(iso: String?): String? {
        val date = parseIsoDate(iso) ?: return null
        return JalaliCalendar.fromLocalDate(date).formatNumeric()
    }

    /** The date part of an RFC 3339 value: `2024-09-22T00:00:00.000Z` → 2024-09-22. */
    fun parseIsoDate(value: String?): LocalDate? {
        if (value.isNullOrBlank()) return null
        return try {
            LocalDate.parse(value.trim().take(10))
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** Google Tasks `due`: the date at midnight UTC (Google discards any time part). */
    fun taskDueValue(isoDate: String): String = "${isoDate}T00:00:00.000Z"

    /** RFC 3339 → epoch millis; 0 for a missing or malformed value. */
    fun parseRfc3339(value: String?): Long {
        if (value.isNullOrBlank()) return 0L
        return try {
            OffsetDateTime.parse(value.trim()).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            runCatching { Instant.parse(value.trim()).toEpochMilli() }.getOrDefault(0L)
        }
    }

    /** Epoch millis → RFC 3339 in UTC (`2024-09-22T08:30:00Z`). */
    fun formatRfc3339(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()
}
