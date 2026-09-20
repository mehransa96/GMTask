package com.example.calendar

import com.github.eloyzone.jalalicalendar.DateConverter
import com.github.eloyzone.jalalicalendar.JalaliDate as LibraryJalaliDate
import java.time.LocalDate
import java.util.Calendar
import java.util.Date

/**
 * Utility class to handle conversion between Gregorian and Persian Jalali calendars.
 * Powered by 'com.github.eloyzone:jalali-calendar' DateConverter engine with full
 * bidirectional conversions across LocalDate, Calendar, Date, Unix epoch timestamps,
 * and the app's internal [JalaliDate] model.
 */
class PersianDateConverter(
    var jalaliYear: Int,
    var jalaliMonth: Int,
    var jalaliDay: Int
) {

    constructor() : this(
        converter.nowAsJalali().year,
        converter.nowAsJalali().monthPersian.value,
        converter.nowAsJalali().day
    )

    constructor(date: Date) : this() {
        val cal = Calendar.getInstance().apply { time = date }
        initFromGregorian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    constructor(epochMillis: Long) : this() {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        initFromGregorian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    constructor(localDate: LocalDate) : this() {
        initFromGregorian(localDate.year, localDate.monthValue, localDate.dayOfMonth)
    }

    constructor(jalaliDate: JalaliDate) : this(
        jalaliDate.year,
        jalaliDate.month,
        jalaliDate.day
    )

    private fun initFromGregorian(gy: Int, gm: Int, gd: Int) {
        val jDate = converter.gregorianToJalali(gy, gm, gd)
        this.jalaliYear = jDate.year
        this.jalaliMonth = jDate.monthPersian.value
        this.jalaliDay = jDate.day
    }

    /**
     * Converts current Persian date to Gregorian (Year, Month 1-12, Day).
     */
    fun toGregorian(): Triple<Int, Int, Int> {
        val localDate = converter.jalaliToGregorian(jalaliYear, jalaliMonth, jalaliDay)
        return Triple(localDate.year, localDate.monthValue, localDate.dayOfMonth)
    }

    /**
     * Converts current Persian date to java.time.LocalDate.
     */
    fun toLocalDate(): LocalDate {
        return converter.jalaliToGregorian(jalaliYear, jalaliMonth, jalaliDay)
    }

    /**
     * Converts current Persian date to a Java Calendar object.
     */
    fun toGregorianCalendar(hour: Int = 0, minute: Int = 0, second: Int = 0): Calendar {
        val (gy, gm, gd) = toGregorian()
        return Calendar.getInstance().apply {
            set(gy, gm - 1, gd, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }
    }

    /**
     * Converts current Persian date to java.util.Date.
     */
    fun toDate(hour: Int = 0, minute: Int = 0): Date {
        return toGregorianCalendar(hour, minute).time
    }

    /**
     * Converts current Persian date to Unix timestamp (epoch milliseconds).
     */
    fun toEpochMillis(hour: Int = 0, minute: Int = 0): Long {
        return toGregorianCalendar(hour, minute).timeInMillis
    }

    /**
     * Returns the corresponding [JalaliDate] model used across the app UI.
     */
    fun toJalaliDate(): JalaliDate {
        return JalaliDate(jalaliYear, jalaliMonth, jalaliDay)
    }

    /**
     * Persian month name (e.g. فروردین, اردیبهشت, ...)
     */
    val monthName: String
        get() = JalaliCalendar.MONTH_NAMES.getOrElse(jalaliMonth - 1) { "" }

    /**
     * Day of week name in Persian (شنبه تا جمعه)
     */
    val dayOfWeekName: String
        get() = JalaliCalendar.getDayOfWeekName(toJalaliDate())

    /**
     * Checks if the Persian year is a leap year (سال کبیسه)
     */
    val isLeapYear: Boolean
        get() = LibraryJalaliDate(jalaliYear, jalaliMonth, jalaliDay).isLeapYear

    /**
     * Formats date as YYYY/MM/DD with optional Persian digits.
     */
    fun formatNumeric(persianDigits: Boolean = false): String {
        return toJalaliDate().formatNumeric(persianDigits)
    }

    /**
     * Formats date human-readable like "25 فروردین 1405".
     */
    fun formatHuman(persianDigits: Boolean = false): String {
        return toJalaliDate().formatHuman(persianDigits)
    }

    companion object {
        private val converter = DateConverter()

        /**
         * Get current date in Persian calendar.
         */
        fun now(): PersianDateConverter = PersianDateConverter()

        /**
         * Converts Gregorian Y/M/D to [PersianDateConverter]
         */
        fun fromGregorian(year: Int, month: Int, day: Int): PersianDateConverter {
            val jDate = converter.gregorianToJalali(year, month, day)
            return PersianDateConverter(jDate.year, jDate.monthPersian.value, jDate.day)
        }

        /**
         * Converts Gregorian [LocalDate] to [PersianDateConverter]
         */
        fun fromLocalDate(localDate: LocalDate): PersianDateConverter {
            return fromGregorian(localDate.year, localDate.monthValue, localDate.dayOfMonth)
        }

        /**
         * Converts epoch milliseconds to [PersianDateConverter]
         */
        fun fromEpochMillis(epochMillis: Long): PersianDateConverter {
            return PersianDateConverter(epochMillis)
        }

        /**
         * Converts [JalaliDate] to Gregorian Triple(year, month, day)
         */
        fun jalaliToGregorian(jalaliDate: JalaliDate): Triple<Int, Int, Int> {
            val localDate = converter.jalaliToGregorian(jalaliDate.year, jalaliDate.month, jalaliDate.day)
            return Triple(localDate.year, localDate.monthValue, localDate.dayOfMonth)
        }

        /**
         * Converts Gregorian (year, month, day) to [JalaliDate]
         */
        fun gregorianToJalali(year: Int, month: Int, day: Int): JalaliDate {
            val jDate = converter.gregorianToJalali(year, month, day)
            return JalaliDate(jDate.year, jDate.monthPersian.value, jDate.day)
        }

        /**
         * Parses "YYYY/MM/DD" string to [PersianDateConverter]
         */
        fun parse(dateString: String): PersianDateConverter? {
            return try {
                val clean = JalaliCalendar.fromPersianDigits(dateString.trim())
                val parts = clean.split("/", "-")
                if (parts.size == 3) {
                    val y = parts[0].toInt()
                    val m = parts[1].toInt()
                    val d = parts[2].toInt()
                    PersianDateConverter(y, m, d)
                } else null
            } catch (e: Exception) {
                null
            }
        }
    }
}
