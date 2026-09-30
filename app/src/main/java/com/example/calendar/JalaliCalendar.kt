package com.example.calendar

import java.time.LocalDate
import java.time.ZoneId

/**
 * A date in the Persian (Jalali / Solar Hijri) calendar.
 *
 * All arithmetic goes through the epoch day (days since 1970-01-01), so month lengths,
 * leap years and Nowruz boundaries are always handled by [JalaliCalendar] instead of being
 * re-derived ad hoc. The type is immutable and ordered chronologically.
 */
data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<JalaliDate> {

    /** `YYYY/MM/DD`, zero padded. This is also the storage format used by the database. */
    fun formatNumeric(persianDigits: Boolean = false): String {
        val y = year.toString().padStart(4, '0')
        val m = month.toString().padStart(2, '0')
        val d = day.toString().padStart(2, '0')
        val res = "$y/$m/$d"
        return if (persianDigits) toPersianDigits(res) else res
    }

    fun getMonthName(): String = JalaliCalendar.monthName(month)

    /** "چهارشنبه، ۸ مهر ۱۴۰۵" (Persian digits: it is shown to users and read in Persian text). */
    fun formatDetailed(): String = toPersianDigits("${getDayOfWeekName()}، $day ${getMonthName()} $year")

    fun getDayOfWeekName(): String = JalaliCalendar.weekdayName(dayOfWeek())

    /** Saturday = 0 … Friday = 6 (the Iranian week). */
    fun dayOfWeek(): Int = JalaliCalendar.dayOfWeekFromEpochDay(toEpochDay())

    fun toEpochDay(): Long = JalaliCalendar.toEpochDay(year, month, day)

    fun toLocalDate(): LocalDate = LocalDate.ofEpochDay(toEpochDay())

    fun plusDays(days: Int): JalaliDate = JalaliCalendar.fromEpochDay(toEpochDay() + days)

    /**
     * Adds calendar months, clamping the day to the target month length
     * (e.g. 31 Shahrivar + 1 month = 30 Mehr, 30 Esfand of a leap year + 12 months = 29 Esfand).
     */
    fun plusMonths(months: Int): JalaliDate {
        val zeroBased = (year * 12L + (month - 1)) + months
        val newYear = Math.floorDiv(zeroBased, 12L).toInt()
        val newMonth = Math.floorMod(zeroBased, 12L).toInt() + 1
        val newDay = minOf(day, JalaliCalendar.getDaysInMonth(newYear, newMonth))
        return JalaliDate(newYear, newMonth, newDay)
    }

    fun isValid(): Boolean = JalaliCalendar.isValid(year, month, day)

    override fun compareTo(other: JalaliDate): Int =
        compareValuesBy(this, other, JalaliDate::year, JalaliDate::month, JalaliDate::day)

    companion object {
        /**
         * Parses `YYYY/MM/DD`. Persian (۰-۹) and Arabic-Indic (٠-٩) digits are accepted.
         * Returns null for malformed input *and* for impossible dates such as 1403/13/01 or
         * 1402/12/30 (1402 is not a leap year), so bad data never propagates into arithmetic.
         */
        fun parse(str: String?): JalaliDate? {
            if (str.isNullOrBlank()) return null
            val parts = PersianText.toLatinDigits(str.trim()).split("/")
            if (parts.size != 3) return null
            val y = parts[0].trim().toIntOrNull() ?: return null
            val m = parts[1].trim().toIntOrNull() ?: return null
            val d = parts[2].trim().toIntOrNull() ?: return null
            if (!JalaliCalendar.isValid(y, m, d)) return null
            return JalaliDate(y, m, d)
        }

        fun toPersianDigits(input: String): String = PersianText.toPersianDigits(input)
    }
}

data class GregorianDate(val year: Int, val month: Int, val day: Int)

/**
 * Persian calendar engine.
 *
 * Uses the well-known "jalaali" algorithm (Borkowski, as implemented by jalaali-js), which
 * matches the official Iranian calendar for years 1..3177. The previous implementation used a
 * plain 33-year arithmetic cycle, which is only an approximation of the break-point table below.
 */
object JalaliCalendar {

    /** Supported Jalali year range of the algorithm (exclusive upper bound). */
    const val MIN_YEAR = 1
    const val MAX_YEAR = 3177

    private const val JULIAN_DAY_OF_EPOCH = 2440588L // JDN of 1970-01-01

    private val BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    private val MONTH_NAMES = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private val WEEKDAY_NAMES = arrayOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه"
    )

    fun monthName(month: Int): String = MONTH_NAMES.getOrElse(month - 1) { "" }

    fun weekdayName(dayOfWeek: Int): String = WEEKDAY_NAMES.getOrElse(dayOfWeek) { "" }

    /** Today in the device's time zone (Asia/Tehran for most users). */
    fun now(): JalaliDate = today(ZoneId.systemDefault())

    fun today(zone: ZoneId): JalaliDate = fromLocalDate(LocalDate.now(zone))

    fun fromLocalDate(date: LocalDate): JalaliDate = fromEpochDay(date.toEpochDay())

    fun getDaysInMonth(year: Int, month: Int): Int = when (month) {
        in 1..6 -> 31
        in 7..11 -> 30
        12 -> if (isLeapYear(year)) 30 else 29
        else -> 30
    }

    fun isLeapYear(year: Int): Boolean {
        if (year < MIN_YEAR || year > MAX_YEAR) return legacyCycleIsLeap(year)
        return jalCal(year).leap == 0
    }

    fun isValid(year: Int, month: Int, day: Int): Boolean =
        year in MIN_YEAR..MAX_YEAR && month in 1..12 && day in 1..getDaysInMonth(year, month)

    /** Saturday = 0, Sunday = 1, … Friday = 6. */
    fun getDayOfWeek(year: Int, month: Int, day: Int): Int =
        dayOfWeekFromEpochDay(toEpochDay(year, month, day))

    fun dayOfWeekFromEpochDay(epochDay: Long): Int {
        // 1970-01-01 was a Thursday, i.e. index 5 in the Saturday-first Iranian week.
        return Math.floorMod(epochDay + 5, 7L).toInt()
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate =
        fromEpochDay(LocalDate.of(gy, gm, gd).toEpochDay())

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): GregorianDate {
        val date = LocalDate.ofEpochDay(toEpochDay(jy, jm, jd))
        return GregorianDate(date.year, date.monthValue, date.dayOfMonth)
    }

    fun toEpochDay(jy: Int, jm: Int, jd: Int): Long {
        val r = jalCal(jy.coerceIn(MIN_YEAR, MAX_YEAR))
        val nowruzEpochDay = LocalDate.of(r.gy, 3, r.march).toEpochDay()
        val dayOfYear = if (jm <= 7) (jm - 1) * 31 else 186 + (jm - 7) * 30
        return nowruzEpochDay + dayOfYear + (jd - 1)
    }

    fun fromEpochDay(epochDay: Long): JalaliDate {
        val gy = LocalDate.ofEpochDay(epochDay).year
        var jy = gy - 621
        val r = jalCal(jy.coerceIn(MIN_YEAR, MAX_YEAR))
        val nowruzEpochDay = LocalDate.of(gy, 3, r.march).toEpochDay()
        var k = (epochDay - nowruzEpochDay).toInt()
        if (k >= 0) {
            if (k <= 185) {
                return JalaliDate(jy, 1 + k / 31, k % 31 + 1)
            }
            k -= 186
        } else {
            // Before Nowruz of this Gregorian year: still in the previous Jalali year.
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        return JalaliDate(jy, 7 + k / 30, k % 30 + 1)
    }

    /** Julian Day Number, occasionally useful for interop with other calendar libraries. */
    fun toJulianDay(date: JalaliDate): Long = date.toEpochDay() + JULIAN_DAY_OF_EPOCH

    private class JalCalResult(val leap: Int, val gy: Int, val march: Int)

    /**
     * Port of `jalCal` from jalaali-js. Returns the number of years since the last leap year
     * ([JalCalResult.leap], 0 means [jy] is itself a leap year), the Gregorian year in which
     * [jy] starts and the March day of that Gregorian year on which Nowruz falls.
     */
    private fun jalCal(jy: Int): JalCalResult {
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        for (i in 1 until BREAKS.size) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += (jump / 33) * 8 + (jump % 33) / 4
            jp = jm
        }
        var n = jy - jp
        leapJ += (n / 33) * 8 + ((n % 33) + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJ += 1
        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return JalCalResult(leap, gy, march)
    }

    /** Simple 33-year cycle, only used outside the supported range to avoid throwing. */
    private fun legacyCycleIsLeap(year: Int): Boolean {
        fun cycle(y: Int): Int {
            val y2 = y + 1595
            return (y2 / 33 * 8) + ((y2 % 33 + 3) / 4)
        }
        return cycle(year + 1) - cycle(year) == 1
    }
}
