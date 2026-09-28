package com.example.calendar

import java.util.Calendar

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) {
    fun formatNumeric(persianDigits: Boolean = false): String {
        val y = year.toString().padStart(4, '0')
        val m = month.toString().padStart(2, '0')
        val d = day.toString().padStart(2, '0')
        val res = "$y/$m/$d"
        return if (persianDigits) toPersianDigits(res) else res
    }

    fun getMonthName(): String {
        return when (month) {
            1 -> "فروردین"
            2 -> "اردیبهشت"
            3 -> "خرداد"
            4 -> "تیر"
            5 -> "مرداد"
            6 -> "شهریور"
            7 -> "مهر"
            8 -> "آبان"
            9 -> "آذر"
            10 -> "دی"
            11 -> "بهمن"
            12 -> "اسفند"
            else -> ""
        }
    }

    fun formatDetailed(): String {
        return "${getDayOfWeekName()}، $day ${getMonthName()} $year"
    }

    fun getDayOfWeekName(): String {
        return when (JalaliCalendar.getDayOfWeek(year, month, day)) {
            0 -> "شنبه"
            1 -> "یکشنبه"
            2 -> "دوشنبه"
            3 -> "سه‌شنبه"
            4 -> "چهارشنبه"
            5 -> "پنج‌شنبه"
            6 -> "جمعه"
            else -> ""
        }
    }

    fun plusDays(days: Int): JalaliDate {
        val g = JalaliCalendar.jalaliToGregorian(year, month, day)
        val cal = Calendar.getInstance().apply {
            set(g.year, g.month - 1, g.day)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return JalaliCalendar.gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    companion object {
        fun parse(str: String): JalaliDate? {
            val parts = str.split("/")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            return JalaliDate(y, m, d)
        }

        fun toPersianDigits(input: String): String {
            val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
            val builder = StringBuilder()
            for (ch in input) {
                if (ch in '0'..'9') {
                    builder.append(persianDigits[ch - '0'])
                } else {
                    builder.append(ch)
                }
            }
            return builder.toString()
        }
    }
}

data class GregorianDate(val year: Int, val month: Int, val day: Int)

object JalaliCalendar {
    fun now(): JalaliDate {
        val cal = Calendar.getInstance()
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun getDaysInMonth(year: Int, month: Int): Int {
        return when {
            month in 1..6 -> 31
            month in 7..11 -> 30
            month == 12 -> if (isLeapYear(year)) 30 else 29
            else -> 30
        }
    }

    fun isLeapYear(year: Int): Boolean {
        val jy2 = year + 1595
        val d1 = (jy2 / 33 * 8) + ((jy2 % 33 + 3) / 4)
        val jy3 = year + 1 + 1595
        val d2 = (jy3 / 33 * 8) + ((jy3 % 33 + 3) / 4)
        return (d2 - d1) == 1
    }

    fun getDayOfWeek(year: Int, month: Int, day: Int): Int {
        // Saturday = 0, Sunday = 1, ... Friday = 6
        val g = jalaliToGregorian(year, month, day)
        val cal = Calendar.getInstance().apply {
            set(g.year, g.month - 1, g.day)
        }
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // 1 = Sunday, 7 = Saturday
        return when (dayOfWeek) {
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

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val g_d_m = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + g_d_m[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): GregorianDate {
        val jy2 = jy + 1595
        var days = -355668 + (365 * jy2) + (jy2 / 33 * 8) + ((jy2 % 33 + 3) / 4) + jd + (if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186)
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val sal_a = intArrayOf(0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > sal_a[gm]) {
            gd -= sal_a[gm]
            gm++
        }
        return GregorianDate(gy, gm, gd)
    }
}
