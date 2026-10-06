package com.example.calendar

import java.time.DateTimeException
import java.time.LocalDate

/**
 * Converts between the Jalali (solar hijri) and Gregorian calendars for the calendar tab's
 * converter. Input comes straight from text fields, so Persian or Latin digits are accepted
 * and every mistake produces a Persian message instead of an exception.
 */
object DateConverter {

    /** Jalali years accepted by the converter (the calendar algorithm's supported range). */
    val JALALI_YEARS = JalaliCalendar.MIN_YEAR until JalaliCalendar.MAX_YEAR

    /** Gregorian years whose dates all fall inside [JALALI_YEARS]. */
    val GREGORIAN_YEARS = (JalaliCalendar.MIN_YEAR + 622)..(JalaliCalendar.MAX_YEAR + 620)

    private val GREGORIAN_MONTHS_FA = listOf(
        "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
    )

    private val GREGORIAN_MONTHS_EN = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    /** One converted day, seen from both calendars. */
    data class Converted(val jalali: JalaliDate, val gregorian: LocalDate)

    sealed interface Result {
        data class Success(val value: Converted) : Result
        data class Error(val messageFa: String) : Result
    }

    fun fromJalali(year: String, month: String, day: String): Result {
        val y = parse(year) ?: return Result.Error("سال را به عدد وارد کنید.")
        val m = parse(month) ?: return Result.Error("ماه را به عدد وارد کنید.")
        val d = parse(day) ?: return Result.Error("روز را به عدد وارد کنید.")
        if (y !in JALALI_YEARS) return Result.Error("سال شمسی باید بین ${JALALI_YEARS.first} و ${JALALI_YEARS.last} باشد.")
        if (m !in 1..12) return Result.Error(com.example.calendar.PersianText.toPersianDigits("ماه شمسی باید بین 1 و 12 باشد."))
        val days = JalaliCalendar.getDaysInMonth(y, m)
        if (d !in 1..days) {
            return Result.Error("${JalaliCalendar.monthName(m)} سال ${PersianText.toPersianDigits(y.toString())} ${PersianText.toPersianDigits(days.toString())} روز دارد.")
        }
        val jalali = JalaliDate(y, m, d)
        return Result.Success(Converted(jalali, jalali.toLocalDate()))
    }

    fun fromGregorian(year: String, month: String, day: String): Result {
        val y = parse(year) ?: return Result.Error("سال را به عدد وارد کنید.")
        val m = parse(month) ?: return Result.Error("ماه را به عدد وارد کنید.")
        val d = parse(day) ?: return Result.Error("روز را به عدد وارد کنید.")
        if (y !in GREGORIAN_YEARS) return Result.Error("سال میلادی باید بین ${GREGORIAN_YEARS.first} و ${GREGORIAN_YEARS.last} باشد.")
        if (m !in 1..12) return Result.Error(com.example.calendar.PersianText.toPersianDigits("ماه میلادی باید بین 1 و 12 باشد."))
        val gregorian = try {
            LocalDate.of(y, m, d)
        } catch (_: DateTimeException) {
            val days = LocalDate.of(y, m, 1).lengthOfMonth()
            return Result.Error("${GREGORIAN_MONTHS_FA[m - 1]} سال ${PersianText.toPersianDigits(y.toString())} ${PersianText.toPersianDigits(days.toString())} روز دارد.")
        }
        return Result.Success(Converted(JalaliCalendar.fromLocalDate(gregorian), gregorian))
    }

    fun gregorianMonthNameFa(month: Int): String = GREGORIAN_MONTHS_FA.getOrElse(month - 1) { "" }

    /** "۲۲ سپتامبر ۲۰۲۶". */
    fun formatGregorianFa(date: LocalDate): String =
        PersianText.toPersianDigits("${date.dayOfMonth} ") + gregorianMonthNameFa(date.monthValue) +
            PersianText.toPersianDigits(" ${date.year}")

    /** "Tuesday, 22 September 2026" — handy to paste into an English message. */
    fun formatGregorianEn(date: LocalDate): String {
        val weekday = date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        return "$weekday, ${date.dayOfMonth} ${GREGORIAN_MONTHS_EN[date.monthValue - 1]} ${date.year}"
    }

    /** "امروز", "فردا", "۳ روز دیگر", "۲ روز پیش"… relative to [today]. */
    fun relativeToToday(date: JalaliDate, today: JalaliDate): String {
        val diff = date.toEpochDay() - today.toEpochDay()
        return when {
            diff == 0L -> "امروز"
            diff == 1L -> "فردا"
            diff == -1L -> "دیروز"
            diff > 0 -> "${PersianText.toPersianDigits(diff.toString())} روز دیگر"
            else -> "${PersianText.toPersianDigits((-diff).toString())} روز پیش"
        }
    }

    /** Gregorian months a Jalali month spans, e.g. "سپتامبر – اکتبر ۲۰۲۶". */
    fun gregorianSpanOfJalaliMonth(year: Int, month: Int): String {
        val first = JalaliDate(year, month, 1).toLocalDate()
        val last = JalaliDate(year, month, JalaliCalendar.getDaysInMonth(year, month)).toLocalDate()
        val firstName = gregorianMonthNameFa(first.monthValue)
        val lastName = gregorianMonthNameFa(last.monthValue)
        return if (first.year == last.year) {
            "$firstName – $lastName ${PersianText.toPersianDigits(last.year.toString())}"
        } else {
            "$firstName ${PersianText.toPersianDigits(first.year.toString())} – $lastName ${PersianText.toPersianDigits(last.year.toString())}"
        }
    }

    private fun parse(raw: String): Int? = PersianText.toLatinDigits(raw.trim()).toIntOrNull()
}
