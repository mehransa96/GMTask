package com.example.calendar

import java.util.Calendar

data class JalaliDate(
    val year: Int,
    val month: Int, // 1-12
    val day: Int    // 1-31
) {
    val monthName: String
        get() = JalaliCalendar.MONTH_NAMES[month - 1]

    fun formatNumeric(persianDigits: Boolean = false): String {
        val str = "%04d/%02d/%02d".format(year, month, day)
        return if (persianDigits) JalaliCalendar.toPersianDigits(str) else str
    }

    fun formatHuman(persianDigits: Boolean = false): String {
        val str = "$day $monthName $year"
        return if (persianDigits) JalaliCalendar.toPersianDigits(str) else str
    }
}

object JalaliCalendar {

    val MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    val WEEKDAY_NAMES = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه"
    )

    val SHORT_WEEKDAY_NAMES = listOf(
        "ش", "ی", "د", "س", "چ", "پ", "ج"
    )

    fun toPersianDigits(input: String): String {
        val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
        val chars = input.toCharArray()
        for (i in chars.indices) {
            val c = chars[i]
            if (c in '0'..'9') {
                chars[i] = persianDigits[c - '0']
            }
        }
        return String(chars)
    }

    fun fromPersianDigits(input: String): String {
        val chars = input.toCharArray()
        for (i in chars.indices) {
            val c = chars[i]
            if (c in '۰'..'۹') {
                chars[i] = '0' + (c - '۰')
            }
        }
        return String(chars)
    }

    fun isLeapJalaliYear(year: Int): Boolean {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        var jp = breaks[0]
        var jump = 0
        for (j in 1 until breaks.size) {
            val jm = breaks[j]
            jump = jm - jp
            if (year < jm) break
            jp = jm
        }
        var n = year - jp
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33 * 33)
        var leap = ((n + 1) % 33) - 1
        if (leap == -1) leap = 4
        return (leap % 4 == 0 && leap != 0)
    }

    fun getDaysInJalaliMonth(year: Int, month: Int): Int {
        return when {
            month in 1..6 -> 31
            month in 7..11 -> 30
            month == 12 -> if (isLeapJalaliYear(year)) 30 else 29
            else -> 30
        }
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gDaysInMonth = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val jDaysInMonth = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 29)

        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd
        for (i in 0 until gm - 1) {
            days += gDaysInMonth[i]
        }

        var jy = -1595 + (33 * (days / 12053))
        days %= 12053

        jy += 4 * (days / 1461)
        days %= 1461

        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }

        var jm = 0
        for (i in 0 until 12) {
            val mDays = jDaysInMonth[i]
            if (days < mDays) {
                jm = i + 1
                break
            }
            days -= mDays
        }
        val jd = days + 1

        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        val jDaysInMonth = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 29)

        var jp = breaks[0]
        var jump = 0
        for (j in 1 until breaks.size) {
            val jmBreak = breaks[j]
            jump = jmBreak - jp
            if (jy < jmBreak) break
            jp = jmBreak
        }
        var n = jy - jp
        var leapJ = -14 + (n / 33 * 8) + ((n % 33 + 3) / 4)
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33 * 33)
        var leap = ((n + 1) % 33) - 1
        if (leap == -1) leap = 4

        var days = 0
        for (i in 0 until jm - 1) {
            days += jDaysInMonth[i]
        }
        days += jd - 1

        val jdn = days + (jy - 979) * 365 + (jy - 979) / 33 * 8 + ((jy - 979) % 33 + 3) / 4 + 2164476

        var l = jdn + 68569
        val nTemp = 4 * l / 146097
        l -= (146097 * nTemp + 3) / 4
        val i = 4000 * (l + 1) / 1461001
        l = l - 1461 * i / 4 + 31
        val j = 80 * l / 2447
        val gd = l - 2447 * j / 80
        l = j / 11
        val gm = j + 2 - 12 * l
        val gy = 100 * (nTemp - 49) + i + l

        return Triple(gy, gm, gd)
    }

    fun now(): JalaliDate {
        val cal = Calendar.getInstance()
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun fromEpochMillis(epochMillis: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun toEpochMillis(jDate: JalaliDate, hour: Int = 0, minute: Int = 0): Long {
        val (gy, gm, gd) = jalaliToGregorian(jDate.year, jDate.month, jDate.day)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun getDayOfWeekIndex(jDate: JalaliDate): Int {
        // Returns 0 for شنبه (Saturday), 1 for یکشنبه (Sunday), ..., 6 for جمعه (Friday)
        val (gy, gm, gd) = jalaliToGregorian(jDate.year, jDate.month, jDate.day)
        val cal = Calendar.getInstance().apply {
            set(gy, gm - 1, gd)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    fun getDayOfWeekName(jDate: JalaliDate): String {
        return WEEKDAY_NAMES[getDayOfWeekIndex(jDate)]
    }
}
