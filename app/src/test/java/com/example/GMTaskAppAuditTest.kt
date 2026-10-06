package com.example

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.data.Converters
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.util.RecurringTaskHelper
import org.junit.Assert.*
import org.junit.Test

/**
 * Comprehensive Audit Test Suite for GMTask application.
 * Verifies core calendar conversions, recurring task logic, data converters,
 * category resolution, and analytics calculations.
 *
 * Authored for Quality Assurance & Public Release Readiness.
 */
class GMTaskAppAuditTest {

    // =========================================================================
    // 1. Jalali Calendar & Date Calculations
    // =========================================================================

    @Test
    fun testJalaliDateFormattingAndParsing() {
        val date = JalaliDate(1403, 7, 6)
        assertEquals("1403/07/06", date.formatNumeric(persianDigits = false))
        // "persianDigits" means display digits: Latin by default, Persian with the setting on.
        assertEquals("1403/07/06", date.formatNumeric(persianDigits = true))
        assertEquals("۱۴۰۳/۰۷/۰۶", com.example.calendar.withPersianDigits { date.formatNumeric(persianDigits = true) })

        val parsed = JalaliDate.parse("1403/07/06")
        assertNotNull(parsed)
        assertEquals(1403, parsed!!.year)
        assertEquals(7, parsed.month)
        assertEquals(6, parsed.day)

        // Invalid format handling
        assertNull(JalaliDate.parse("invalid"))
        assertNull(JalaliDate.parse("1403-07-06"))
        assertNull(JalaliDate.parse("1403/07"))
    }

    @Test
    fun testPersianMonthNames() {
        assertEquals("فروردین", JalaliDate(1403, 1, 1).getMonthName())
        assertEquals("شهریور", JalaliDate(1403, 6, 31).getMonthName())
        assertEquals("مهر", JalaliDate(1403, 7, 1).getMonthName())
        assertEquals("اسفند", JalaliDate(1403, 12, 29).getMonthName())
    }

    @Test
    fun testLeapYearCalculations() {
        // 1403 is a known Persian leap year (30 days in Esfand)
        assertTrue(JalaliCalendar.isLeapYear(1403))
        assertEquals(30, JalaliCalendar.getDaysInMonth(1403, 12))

        // 1402 is a normal year (29 days in Esfand)
        assertFalse(JalaliCalendar.isLeapYear(1402))
        assertEquals(29, JalaliCalendar.getDaysInMonth(1402, 12))

        // First 6 months always have 31 days
        for (m in 1..6) {
            assertEquals(31, JalaliCalendar.getDaysInMonth(1403, m))
        }

        // Months 7 to 11 always have 30 days
        for (m in 7..11) {
            assertEquals(30, JalaliCalendar.getDaysInMonth(1403, m))
        }
    }

    @Test
    fun testGregorianJalaliConversion() {
        // Nowruz 1403 was March 20, 2024
        val jalali = JalaliCalendar.gregorianToJalali(2024, 3, 20)
        assertEquals(1403, jalali.year)
        assertEquals(1, jalali.month)
        assertEquals(1, jalali.day)

        val gregorian = JalaliCalendar.jalaliToGregorian(1403, 1, 1)
        assertEquals(2024, gregorian.year)
        assertEquals(3, gregorian.month)
        assertEquals(20, gregorian.day)
    }

    @Test
    fun testDayOfWeekCalculation() {
        // 1403/01/01 (2024-03-20) was a Wednesday (چهارشنبه = 4)
        val dow = JalaliCalendar.getDayOfWeek(1403, 1, 1)
        assertEquals(4, dow) // 0=Shanbeh, 1=Yekshanbeh, 2=Doshanbeh, 3=Seshanbeh, 4=Chaharshanbeh
        assertEquals("چهارشنبه", JalaliDate(1403, 1, 1).getDayOfWeekName())
    }

    @Test
    fun testPlusDaysAcrossMonthBoundaries() {
        val date = JalaliDate(1403, 6, 31) // Last day of Shahrivar
        val nextDay = date.plusDays(1) // Should be 1403/07/01 (First day of Mehr)
        assertEquals(1403, nextDay.year)
        assertEquals(7, nextDay.month)
        assertEquals(1, nextDay.day)

        // Across year boundary
        val lastDayOf1402 = JalaliDate(1402, 12, 29)
        val nowruz1403 = lastDayOf1402.plusDays(1)
        assertEquals(1403, nowruz1403.year)
        assertEquals(1, nowruz1403.month)
        assertEquals(1, nowruz1403.day)
    }

    @Test
    fun testPersianHolidaysLookup() {
        // Nowruz holiday check
        val holiday = PersianHolidays.getHoliday(1403, 1, 1)
        assertNotNull(holiday)
        assertTrue(holiday!!.title.contains("نوروز"))

        // Friday check
        assertTrue(PersianHolidays.isFriday(1403, 1, 3)) // Friday
    }

    // =========================================================================
    // 2. Recurring Task Engine
    // =========================================================================

    @Test
    fun testDailyRecurrenceCalculation() {
        val nextDate = RecurringTaskHelper.calculateNextDueDate(
            currentDateStr = "1403/07/10",
            recurrence = TaskRecurrence.DAILY,
            interval = 1
        )
        assertEquals("1403/07/11", nextDate)

        val nextDateInterval3 = RecurringTaskHelper.calculateNextDueDate(
            currentDateStr = "1403/07/10",
            recurrence = TaskRecurrence.DAILY,
            interval = 3
        )
        assertEquals("1403/07/13", nextDateInterval3)
    }

    @Test
    fun testMonthlyRecurrenceCalculationWithDayClipping() {
        // Moving from Farvardin 31 (31-day month) to Mehr (30-day month)
        // 6 months later: Month 7
        val nextDate = RecurringTaskHelper.calculateNextDueDate(
            currentDateStr = "1403/01/31",
            recurrence = TaskRecurrence.MONTHLY,
            interval = 6
        )
        // Month 7 only has 30 days, so day 31 must be clipped to 30
        assertEquals("1403/07/30", nextDate)
    }

    @Test
    fun testRecurringTaskOccurrencesLimits() {
        val baseTask = TaskEntity(
            id = 10,
            title = "جلسه هفتگی",
            dueDateJalali = "1403/07/10",
            recurrence = TaskRecurrence.DAILY,
            recurrenceCount = 3,
            recurrenceCurrentIndex = 1
        )

        // First occurrence should generate next (index becomes 2)
        val next1 = RecurringTaskHelper.createNextOccurrence(baseTask)
        assertNotNull(next1)
        assertEquals(2, next1!!.recurrenceCurrentIndex)
        assertEquals(10L, next1.parentRecurringTaskId)

        // Second occurrence should generate next (index becomes 3)
        val next2 = RecurringTaskHelper.createNextOccurrence(next1)
        assertNotNull(next2)
        assertEquals(3, next2!!.recurrenceCurrentIndex)

        // Third occurrence has reached limit (3 >= 3) -> should return null
        val next3 = RecurringTaskHelper.createNextOccurrence(next2)
        assertNull(next3)
    }

    @Test
    fun testRecurringTaskEndDateLimit() {
        val baseTask = TaskEntity(
            id = 20,
            title = "دارو روزانه",
            dueDateJalali = "1403/07/28",
            recurrence = TaskRecurrence.DAILY,
            recurrenceInterval = 5,
            recurrenceEndDateJalali = "1403/07/30" // Expires on 30th
        )

        // Next due date would be 1403/08/03 which exceeds recurrenceEndDate
        val next = RecurringTaskHelper.createNextOccurrence(baseTask)
        assertNull(next)
    }

    // =========================================================================
    // 3. Room TypeConverters
    // =========================================================================

    @Test
    fun testConvertersPriority() {
        val converters = Converters()
        assertEquals("URGENT", converters.fromPriority(TaskPriority.URGENT))
        assertEquals(TaskPriority.URGENT, converters.toPriority("URGENT"))

        // Graceful fallback on null or corrupt string
        assertEquals(TaskPriority.MEDIUM, converters.toPriority(null))
        assertEquals(TaskPriority.MEDIUM, converters.toPriority("UNKNOWN_PRIORITY"))
    }

    @Test
    fun testConvertersRecurrence() {
        val converters = Converters()
        assertEquals("WEEKLY", converters.fromRecurrence(TaskRecurrence.WEEKLY))
        assertEquals(TaskRecurrence.WEEKLY, converters.toRecurrence("WEEKLY"))

        // Graceful fallback on null or corrupt string
        assertEquals(TaskRecurrence.NONE, converters.toRecurrence(null))
        assertEquals(TaskRecurrence.NONE, converters.toRecurrence("GARBAGE"))
    }

    // =========================================================================
    // 4. Task Categories Resolution
    // =========================================================================

    @Test
    fun testCategoryResolution() {
        val workCat = TaskCategories.getCategoryInfo("کاری")
        assertEquals("کاری", workCat.titleFa)
        assertEquals("#3B82F6", workCat.colorHex)

        // Custom / unknown category falls back safely without crash
        val customCat = TaskCategories.getCategoryInfo("پروژه آلفا")
        assertEquals("پروژه آلفا", customCat.titleFa)
        assertNotNull(customCat.icon)
    }

    // =========================================================================
    // 5. Workload Analytics & Statistics
    // =========================================================================

    @Test
    fun testWorkloadStatisticsFromRealTasks() {
        // The report's figures are computed from tasks (the old test only read back the fields
        // of a data class that belonged to the removed demo screen).
        val today = JalaliDate(1405, 7, 8)
        fun day(back: Int) = today.plusDays(-back).formatNumeric(false)
        val tasks = (0 until 7).map { TaskEntity(title = "done$it", dueDateJalali = day(it % 3), isCompleted = true) } +
            listOf(
                TaskEntity(title = "open-today", dueDateJalali = day(0)),
                TaskEntity(title = "open-late", dueDateJalali = day(2)),
                TaskEntity(title = "open-later", dueDateJalali = today.plusDays(3).formatNumeric(false))
            )
        val report = com.example.util.PeriodReport.build(tasks, today, 7)
        assertEquals(9, report.planned) // the future task is outside the last 7 days
        assertEquals(7, report.completed)
        assertEquals(77, report.rate)
        assertEquals(1, report.overdue)
        assertEquals(3, report.streak)
    }
}
