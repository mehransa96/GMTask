package com.example.calendar

/**
 * Detailed holiday info for official Iranian national and religious holidays.
 */
data class HolidayInfo(
    val title: String,
    val isOfficialHoliday: Boolean = true,
    val description: String? = null
)

/**
 * Data item representing a holiday within a specific month.
 */
data class MonthHolidayItem(
    val day: Int,
    val title: String,
    val isOfficial: Boolean = true
)

/**
 * Comprehensive, verified Iranian Official Calendar Holidays (گاه‌شماری رسمی جمهوری اسلامی ایران).
 * Covers fixed solar national holidays and lunar religious holidays for years 1402 to 1408.
 */
object PersianHolidays {

    /**
     * Fixed solar holidays that occur on the exact same Jalali date every year.
     */
    private val fixedSolarHolidays = mapOf(
        Pair(1, 1) to "آغاز جشن نوروز (سال نو)",
        Pair(1, 2) to "عید نوروز",
        Pair(1, 3) to "عید نوروز",
        Pair(1, 4) to "عید نوروز",
        Pair(1, 12) to "روز جمهوری اسلامی ایران",
        Pair(1, 13) to "روز طبیعت (سیزده‌بدر)",
        Pair(3, 14) to "رحلت حضرت امام خمینی (ره)",
        Pair(3, 15) to "قیام خونین ۱۵ خرداد",
        Pair(11, 22) to "پیروزی انقلاب اسلامی ایران",
        Pair(12, 29) to "روز ملی شدن صنعت نفت ایران"
    )

    /**
     * Year-specific official holidays (mainly lunar Hijri holidays converted to Jalali calendar)
     * Key: Triple(year, month, day) -> Description
     */
    private val lunarHolidaysMap = mutableMapOf<Triple<Int, Int, Int>, String>().apply {
        // --- 1402 ---
        put(Triple(1402, 1, 2), "شهادت حضرت علی (ع)")
        put(Triple(1402, 1, 13), "روز طبیعت")
        put(Triple(1402, 2, 2), "عید سعید فطر")
        put(Triple(1402, 2, 3), "تعطیل به مناسبت عید سعید فطر")
        put(Triple(1402, 2, 26), "شهادت امام جعفر صادق (ع)")
        put(Triple(1402, 4, 8), "عید سعید قربان")
        put(Triple(1402, 4, 16), "عید سعید غدیر خم")
        put(Triple(1402, 5, 5), "تاسوعای حسینی")
        put(Triple(1402, 5, 6), "عاشورای حسینی")
        put(Triple(1402, 6, 15), "اربعین حسینی")
        put(Triple(1402, 6, 23), "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)")
        put(Triple(1402, 6, 25), "شهادت امام رضا (ع)")
        put(Triple(1402, 7, 1), "شهادت امام حسن عسکری (ع)")
        put(Triple(1402, 7, 10), "میلاد رسول اکرم (ص) و امام جعفر صادق (ع)")
        put(Triple(1402, 9, 26), "شهادت حضرت فاطمه زهرا (س)")
        put(Triple(1402, 11, 5), "ولادت امام علی (ع) و روز پدر")
        put(Triple(1402, 11, 19), "مبعث حضرت رسول اکرم (ص)")
        put(Triple(1402, 12, 6), "ولادت حضرت قائم (عج) و جشن نیمه شعبان")

        // --- 1403 ---
        put(Triple(1403, 1, 13), "شهادت حضرت علی (ع) و روز طبیعت")
        put(Triple(1403, 1, 22), "عید سعید فطر")
        put(Triple(1403, 1, 23), "تعطیل به مناسبت عید سعید فطر")
        put(Triple(1403, 2, 15), "شهادت امام جعفر صادق (ع)")
        put(Triple(1403, 3, 28), "عید سعید قربان")
        put(Triple(1403, 4, 5), "عید سعید غدیر خم")
        put(Triple(1403, 4, 25), "تاسوعای حسینی")
        put(Triple(1403, 4, 26), "عاشورای حسینی")
        put(Triple(1403, 6, 4), "اربعین حسینی")
        put(Triple(1403, 6, 12), "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)")
        put(Triple(1403, 6, 14), "شهادت امام رضا (ع)")
        put(Triple(1403, 6, 22), "شهادت امام حسن عسکری (ع)")
        put(Triple(1403, 6, 31), "میلاد رسول اکرم (ص) و امام جعفر صادق (ع)")
        put(Triple(1403, 9, 15), "شهادت حضرت فاطمه زهرا (س)")
        put(Triple(1403, 10, 25), "ولادت امام علی (ع) و روز پدر")
        put(Triple(1403, 11, 9), "مبعث حضرت رسول اکرم (ص)")
        put(Triple(1403, 11, 27), "ولادت حضرت قائم (عج) و جشن نیمه شعبان")

        // --- 1404 (مصوب شورای فرهنگ عمومی کشور) ---
        put(Triple(1404, 1, 2), "شهادت حضرت علی (ع) و عید نوروز")
        put(Triple(1404, 1, 11), "عید سعید فطر")
        put(Triple(1404, 1, 12), "روز جمهوری اسلامی ایران و تعطیل به مناسبت عید فطر")
        put(Triple(1404, 2, 4), "شهادت امام جعفر صادق (ع)")
        put(Triple(1404, 3, 16), "عید سعید قربان")
        put(Triple(1404, 3, 24), "عید سعید غدیر خم")
        put(Triple(1404, 4, 14), "تاسوعای حسینی")
        put(Triple(1404, 4, 15), "عاشورای حسینی")
        put(Triple(1404, 5, 23), "اربعین حسینی")
        put(Triple(1404, 5, 31), "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)")
        put(Triple(1404, 6, 2), "شهادت امام رضا (ع)")
        put(Triple(1404, 6, 10), "شهادت امام حسن عسکری (ع)")
        put(Triple(1404, 6, 19), "میلاد حضرت رسول اکرم (ص) و امام جعفر صادق (ع)")
        put(Triple(1404, 9, 3), "شهادت حضرت فاطمه زهرا (س)")
        put(Triple(1404, 10, 13), "ولادت حضرت امام علی (ع) و روز پدر")
        put(Triple(1404, 10, 27), "مبعث حضرت رسول اکرم (ص)")
        put(Triple(1404, 11, 15), "ولادت حضرت قائم (عج) و جشن نیمه شعبان")
        put(Triple(1404, 12, 20), "شهادت حضرت علی (ع)")

        // --- 1405 ---
        put(Triple(1405, 1, 1), "آغاز سال نو و عید سعید فطر")
        put(Triple(1405, 1, 2), "عید نوروز و تعطیل به مناسبت عید فطر")
        put(Triple(1405, 1, 24), "شهادت امام جعفر صادق (ع)")
        put(Triple(1405, 3, 6), "عید سعید قربان")
        put(Triple(1405, 3, 14), "رحلت امام خمینی (ره) و عید سعید غدیر خم")
        put(Triple(1405, 4, 3), "تاسوعای حسینی")
        put(Triple(1405, 4, 4), "عاشورای حسینی")
        put(Triple(1405, 5, 13), "اربعین حسینی")
        put(Triple(1405, 5, 21), "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)")
        put(Triple(1405, 5, 23), "شهادت امام رضا (ع)")
        put(Triple(1405, 5, 31), "شهادت امام حسن عسکری (ع)")
        put(Triple(1405, 6, 9), "میلاد رسول اکرم (ص) و امام جعفر صادق (ع)")
        put(Triple(1405, 8, 22), "شهادت حضرت فاطمه زهرا (س)")
        put(Triple(1405, 10, 2), "ولادت امام علی (ع) و روز پدر")
        put(Triple(1405, 10, 16), "مبعث حضرت رسول اکرم (ص)")
        put(Triple(1405, 11, 4), "ولادت حضرت قائم (عج) و جشن نیمه شعبان")
        put(Triple(1405, 12, 9), "شهادت حضرت علی (ع)")
        put(Triple(1405, 12, 19), "عید سعید فطر")
        put(Triple(1405, 12, 20), "تعطیل به مناسبت عید سعید فطر")

        // --- 1406 ---
        put(Triple(1406, 1, 14), "شهادت امام جعفر صادق (ع)")
        put(Triple(1406, 2, 27), "عید سعید قربان")
        put(Triple(1406, 3, 4), "عید سعید غدیر خم")
        put(Triple(1406, 3, 23), "تاسوعای حسینی")
        put(Triple(1406, 3, 24), "عاشورای حسینی")
        put(Triple(1406, 5, 2), "اربعین حسینی")
        put(Triple(1406, 5, 10), "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)")
        put(Triple(1406, 5, 12), "شهادت امام رضا (ع)")
        put(Triple(1406, 5, 20), "شهادت امام حسن عسکری (ع)")
        put(Triple(1406, 5, 29), "میلاد رسول اکرم (ص) و امام جعفر صادق (ع)")
        put(Triple(1406, 8, 11), "شهادت حضرت فاطمه زهرا (س)")
        put(Triple(1406, 9, 22), "ولادت امام علی (ع) و روز پدر")
        put(Triple(1406, 10, 6), "مبعث رسول اکرم (ص)")
        put(Triple(1406, 10, 24), "ولادت حضرت قائم (عج) و جشن نیمه شعبان")
        put(Triple(1406, 11, 28), "شهادت حضرت علی (ع)")
        put(Triple(1406, 12, 9), "عید سعید فطر")
        put(Triple(1406, 12, 10), "تعطیل به مناسبت عید سعید فطر")

        // --- 1407 ---
        put(Triple(1407, 1, 3), "شهادت امام جعفر صادق (ع)")
        put(Triple(1407, 2, 15), "عید سعید قربان")
        put(Triple(1407, 2, 23), "عید سعید غدیر خم")
        put(Triple(1407, 3, 12), "تاسوعای حسینی")
        put(Triple(1407, 3, 13), "عاشورای حسینی")
        put(Triple(1407, 4, 22), "اربعین حسینی")
        put(Triple(1407, 4, 30), "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)")
        put(Triple(1407, 5, 1), "شهادت امام رضا (ع)")
        put(Triple(1407, 5, 9), "شهادت امام حسن عسکری (ع)")
        put(Triple(1407, 5, 18), "میلاد رسول اکرم (ص) و امام جعفر صادق (ع)")
        put(Triple(1407, 7, 30), "شهادت حضرت فاطمه زهرا (س)")
        put(Triple(1407, 9, 11), "ولادت امام علی (ع) و روز پدر")
        put(Triple(1407, 9, 25), "مبعث رسول اکرم (ص)")
        put(Triple(1407, 10, 13), "ولادت حضرت قائم (عج) و جشن نیمه شعبان")
        put(Triple(1407, 11, 17), "شهادت حضرت علی (ع)")
        put(Triple(1407, 11, 27), "عید سعید فطر")
        put(Triple(1407, 11, 28), "تعطیل به مناسبت عید سعید فطر")

        // --- 1408 ---
        put(Triple(1408, 1, 23), "شهادت امام جعفر صادق (ع)")
        put(Triple(1408, 2, 4), "عید سعید قربان")
        put(Triple(1408, 2, 12), "عید سعید غدیر خم")
        put(Triple(1408, 3, 1), "تاسوعای حسینی")
        put(Triple(1408, 3, 2), "عاشورای حسینی")
        put(Triple(1408, 4, 11), "اربعین حسینی")
        put(Triple(1408, 4, 19), "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)")
        put(Triple(1408, 4, 21), "شهادت امام رضا (ع)")
        put(Triple(1408, 4, 29), "شهادت امام حسن عسکری (ع)")
        put(Triple(1408, 5, 7), "میلاد رسول اکرم (ص) و امام جعفر صادق (ع)")
        put(Triple(1408, 7, 19), "شهادت حضرت فاطمه زهرا (س)")
        put(Triple(1408, 8, 30), "ولادت امام علی (ع) و روز پدر")
        put(Triple(1408, 9, 14), "مبعث رسول اکرم (ص)")
        put(Triple(1408, 10, 2), "ولادت حضرت قائم (عج) و جشن نیمه شعبان")
        put(Triple(1408, 11, 6), "شهادت حضرت علی (ع)")
        put(Triple(1408, 11, 16), "عید سعید فطر")
        put(Triple(1408, 11, 17), "تعطیل به مناسبت عید سعید فطر")
    }

    /**
     * Returns holiday information if the date is an official holiday, or null otherwise.
     */
    fun getHoliday(year: Int, month: Int, day: Int): HolidayInfo? {
        // 1. Check specific lunar holiday for this year
        val lunarHoliday = lunarHolidaysMap[Triple(year, month, day)]
        if (lunarHoliday != null) {
            return HolidayInfo(lunarHoliday, isOfficialHoliday = true)
        }

        // 2. Check fixed solar holiday
        val solarHoliday = fixedSolarHolidays[Pair(month, day)]
        if (solarHoliday != null) {
            return HolidayInfo(solarHoliday, isOfficialHoliday = true)
        }

        // 3. Leap year 30th Esfand
        if (month == 12 && day == 30 && JalaliCalendar.isLeapYear(year)) {
            return HolidayInfo("روز پایان سال (کبیسه)", isOfficialHoliday = true)
        }

        return null
    }

    /**
     * Returns all official holidays in the specified Jalali year and month, sorted by day.
     */
    fun getMonthHolidays(year: Int, month: Int): List<MonthHolidayItem> {
        val daysInMonth = JalaliCalendar.getDaysInMonth(year, month)
        val holidays = mutableListOf<MonthHolidayItem>()

        for (day in 1..daysInMonth) {
            val holiday = getHoliday(year, month, day)
            if (holiday != null) {
                holidays.add(MonthHolidayItem(day = day, title = holiday.title, isOfficial = holiday.isOfficialHoliday))
            }
        }
        return holidays.sortedBy { it.day }
    }

    /**
     * Checks if the given date is an official national/religious holiday or Friday.
     */
    fun isHolidayOrFriday(year: Int, month: Int, day: Int): Boolean {
        if (isFriday(year, month, day)) return true
        return getHoliday(year, month, day) != null
    }

    /**
     * Checks if the given date is Friday (official weekly weekend holiday).
     */
    fun isFriday(year: Int, month: Int, day: Int): Boolean {
        return JalaliCalendar.getDayOfWeek(year, month, day) == 6
    }

    /**
     * Returns holiday information for today if today is an official holiday.
     */
    fun getTodayHoliday(): HolidayInfo? {
        val today = JalaliCalendar.now()
        return getHoliday(today.year, today.month, today.day)
    }

    /**
     * Checks if today is an official holiday or Friday.
     */
    fun isTodayHolidayOrFriday(): Boolean {
        val today = JalaliCalendar.now()
        return isHolidayOrFriday(today.year, today.month, today.day)
    }
}
