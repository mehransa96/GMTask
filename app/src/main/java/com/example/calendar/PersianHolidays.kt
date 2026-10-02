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
 * Official holidays of the Iranian calendar (تقویم رسمی جمهوری اسلامی ایران).
 *
 * Fixed solar holidays repeat every year. Religious holidays follow the lunar Hijri calendar as
 * announced for Iran, so they are listed per Jalali year for [FIRST_YEAR]..[LAST_YEAR]:
 * - 1402–1406: checked against the published official calendars (Calendar Centre of the
 *   University of Tehran, as reproduced by bahesab.ir and nayrika.com).
 * - From [FIRST_PROVISIONAL_YEAR]: forecast from the moon-sighting pattern used in Iran (the
 *   Umm al-Qura date plus one day, which matched every holiday of 1405 and 1406 but Imam Reza's,
 *   which falls on the last day of Safar). The official announcement can move one of these by a
 *   day; such holidays carry [HolidayInfo.description] saying so.
 *
 * When one day has several occasions (Nowruz and Eid al-Fitr in 1405, for example), their titles
 * are joined.
 */
object PersianHolidays {

    const val FIRST_YEAR = 1402
    const val LAST_YEAR = 1408
    const val FIRST_PROVISIONAL_YEAR = 1407

    const val PROVISIONAL_NOTE = "پیش‌بینی بر اساس تقویم قمری؛ ممکن است با اعلام رسمی یک روز جابه‌جا شود."

    /** Fixed solar holidays that fall on the same Jalali date every year. */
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

    private const val SADEGH = "شهادت امام جعفر صادق (ع)"
    private const val FITR = "عید سعید فطر"
    private const val FITR_2 = "تعطیل به مناسبت عید سعید فطر"
    private const val ADHA = "عید سعید قربان"
    private const val GHADIR = "عید سعید غدیر خم"
    private const val TASUA = "تاسوعای حسینی"
    private const val ASHURA = "عاشورای حسینی"
    private const val ARBAEEN = "اربعین حسینی"
    private const val PROPHET_PASSING = "رحلت رسول اکرم (ص) و شهادت امام حسن مجتبی (ع)"
    private const val REZA = "شهادت امام رضا (ع)"
    private const val ASKARI = "شهادت امام حسن عسکری (ع)"
    private const val PROPHET_BIRTH = "میلاد رسول اکرم (ص) و امام جعفر صادق (ع)"
    private const val FATEMEH = "شهادت حضرت فاطمه زهرا (س)"
    private const val ALI_BIRTH = "ولادت امام علی (ع) و روز پدر"
    private const val MABATH = "مبعث حضرت رسول اکرم (ص)"
    private const val QAEM = "ولادت حضرت قائم (عج) و جشن نیمه شعبان"
    private const val ALI_MARTYRDOM = "شهادت حضرت علی (ع)"

    /** Religious (lunar) holidays per Jalali year: (month, day) to occasion. */
    private val religiousHolidays: Map<Int, List<Triple<Int, Int, String>>> = mapOf(
        1402 to listOf(
            Triple(1, 2, ALI_MARTYRDOM), Triple(2, 2, FITR), Triple(2, 3, FITR_2), Triple(2, 26, SADEGH),
            Triple(4, 8, ADHA), Triple(4, 16, GHADIR), Triple(5, 5, TASUA), Triple(5, 6, ASHURA),
            Triple(6, 15, ARBAEEN), Triple(6, 23, PROPHET_PASSING), Triple(6, 25, REZA), Triple(7, 1, ASKARI),
            Triple(7, 10, PROPHET_BIRTH), Triple(9, 26, FATEMEH), Triple(11, 5, ALI_BIRTH), Triple(11, 19, MABATH),
            Triple(12, 6, QAEM)
        ),
        1403 to listOf(
            Triple(1, 13, ALI_MARTYRDOM), Triple(1, 22, FITR), Triple(1, 23, FITR_2), Triple(2, 15, SADEGH),
            Triple(3, 28, ADHA), Triple(4, 5, GHADIR), Triple(4, 25, TASUA), Triple(4, 26, ASHURA),
            Triple(6, 4, ARBAEEN), Triple(6, 12, PROPHET_PASSING), Triple(6, 14, REZA), Triple(6, 22, ASKARI),
            Triple(6, 31, PROPHET_BIRTH), Triple(9, 15, FATEMEH), Triple(10, 25, ALI_BIRTH), Triple(11, 9, MABATH),
            Triple(11, 27, QAEM)
        ),
        1404 to listOf(
            Triple(1, 2, ALI_MARTYRDOM), Triple(1, 11, FITR), Triple(1, 12, FITR_2), Triple(2, 4, SADEGH),
            Triple(3, 16, ADHA), Triple(3, 24, GHADIR), Triple(4, 14, TASUA), Triple(4, 15, ASHURA),
            Triple(5, 23, ARBAEEN), Triple(5, 31, PROPHET_PASSING), Triple(6, 2, REZA), Triple(6, 10, ASKARI),
            Triple(6, 19, PROPHET_BIRTH), Triple(9, 3, FATEMEH), Triple(10, 13, ALI_BIRTH), Triple(10, 27, MABATH),
            Triple(11, 15, QAEM), Triple(12, 20, ALI_MARTYRDOM)
        ),
        1405 to listOf(
            Triple(1, 1, FITR), Triple(1, 2, FITR_2), Triple(1, 25, SADEGH),
            Triple(3, 6, ADHA), Triple(3, 14, GHADIR), Triple(4, 3, TASUA), Triple(4, 4, ASHURA),
            Triple(5, 13, ARBAEEN), Triple(5, 21, PROPHET_PASSING), Triple(5, 22, REZA), Triple(5, 30, ASKARI),
            Triple(6, 8, PROPHET_BIRTH), Triple(8, 22, FATEMEH), Triple(10, 2, ALI_BIRTH), Triple(10, 16, MABATH),
            Triple(11, 4, QAEM), Triple(12, 9, ALI_MARTYRDOM), Triple(12, 19, FITR), Triple(12, 20, FITR_2)
        ),
        1406 to listOf(
            Triple(1, 14, SADEGH), Triple(2, 27, ADHA), Triple(3, 4, GHADIR), Triple(3, 25, TASUA), Triple(3, 26, ASHURA),
            Triple(5, 3, ARBAEEN), Triple(5, 11, PROPHET_PASSING), Triple(5, 12, REZA), Triple(5, 20, ASKARI),
            Triple(5, 29, PROPHET_BIRTH), Triple(8, 12, FATEMEH), Triple(9, 21, ALI_BIRTH), Triple(10, 5, MABATH),
            Triple(10, 23, QAEM), Triple(11, 29, ALI_MARTYRDOM), Triple(12, 8, FITR), Triple(12, 9, FITR_2)
        ),
        1407 to listOf(
            Triple(1, 3, SADEGH), Triple(2, 17, ADHA), Triple(2, 25, GHADIR), Triple(3, 14, TASUA), Triple(3, 15, ASHURA),
            Triple(4, 24, ARBAEEN), Triple(5, 1, PROPHET_PASSING), Triple(5, 2, REZA), Triple(5, 10, ASKARI),
            Triple(5, 19, PROPHET_BIRTH), Triple(8, 1, FATEMEH), Triple(9, 11, ALI_BIRTH), Triple(9, 25, MABATH),
            Triple(10, 12, QAEM), Triple(11, 18, ALI_MARTYRDOM), Triple(11, 27, FITR), Triple(11, 28, FITR_2),
            Triple(12, 21, SADEGH)
        ),
        1408 to listOf(
            Triple(2, 6, ADHA), Triple(2, 14, GHADIR), Triple(3, 3, TASUA), Triple(3, 4, ASHURA),
            Triple(4, 13, ARBAEEN), Triple(4, 21, PROPHET_PASSING), Triple(4, 22, REZA), Triple(4, 31, ASKARI),
            Triple(5, 9, PROPHET_BIRTH), Triple(7, 21, FATEMEH), Triple(8, 30, ALI_BIRTH), Triple(9, 14, MABATH),
            Triple(10, 2, QAEM), Triple(11, 7, ALI_MARTYRDOM), Triple(11, 17, FITR), Triple(11, 18, FITR_2),
            Triple(12, 11, SADEGH)
        )
    )

    private val religiousByDate: Map<Triple<Int, Int, Int>, List<String>> =
        religiousHolidays.flatMap { (year, days) -> days.map { (m, d, title) -> Triple(year, m, d) to title } }
            .groupBy({ it.first }, { it.second })

    /** Whether religious holidays of [year] are known; outside this range only solar ones are shown. */
    fun hasReligiousHolidays(year: Int): Boolean = year in religiousHolidays

    /** Whether the religious holidays of [year] are a forecast rather than the published calendar. */
    fun isProvisional(year: Int): Boolean = year >= FIRST_PROVISIONAL_YEAR

    /**
     * Returns holiday information if the date is an official holiday, or null otherwise.
     */
    fun getHoliday(year: Int, month: Int, day: Int): HolidayInfo? {
        val religious = religiousByDate[Triple(year, month, day)].orEmpty()
        val solar = fixedSolarHolidays[Pair(month, day)]
        // Nowruz and the other solar days read first; a religious occasion on the same day follows.
        val titles = (listOfNotNull(solar) + religious).distinct()
        if (titles.isEmpty()) return null
        return HolidayInfo(
            title = titles.joinToString(" · "),
            isOfficialHoliday = true,
            description = PROVISIONAL_NOTE.takeIf { religious.isNotEmpty() && isProvisional(year) }
        )
    }

    /**
     * The first official holiday strictly after [from] (Fridays are not counted), looking at most
     * [withinDays] ahead; null when there is none in that window (for example beyond the years
     * whose religious holidays are known, where only the solar ones remain).
     */
    fun nextHoliday(from: JalaliDate, withinDays: Int = 400): Pair<JalaliDate, HolidayInfo>? {
        for (offset in 1..withinDays) {
            val day = from.plusDays(offset)
            getHoliday(day.year, day.month, day.day)?.let { return day to it }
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
