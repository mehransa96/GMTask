package com.example.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianHolidaysTest {

    private fun days(year: Int, month: Int) = PersianHolidays.getMonthHolidays(year, month).map { it.day }

    /** The official 1405 calendar: 26 holidays that are not solar-only repeats. */
    @Test
    fun year1405MatchesThePublishedCalendar() {
        assertEquals(listOf(1, 2, 3, 4, 12, 13, 25), days(1405, 1))
        assertEquals(emptyList<Int>(), days(1405, 2))
        assertEquals(listOf(6, 14, 15), days(1405, 3))
        assertEquals(listOf(3, 4), days(1405, 4))
        assertEquals(listOf(13, 21, 22, 30), days(1405, 5))
        assertEquals(listOf(8), days(1405, 6))
        assertEquals(emptyList<Int>(), days(1405, 7))
        assertEquals(listOf(22), days(1405, 8))
        assertEquals(emptyList<Int>(), days(1405, 9))
        assertEquals(listOf(2, 16), days(1405, 10))
        assertEquals(listOf(4, 22), days(1405, 11))
        assertEquals(listOf(9, 19, 20, 29), days(1405, 12))
        val total = (1..12).sumOf { days(1405, it).size }
        assertEquals(26, total)
    }

    @Test
    fun year1406MatchesThePublishedCalendar() {
        assertEquals(listOf(1, 2, 3, 4, 12, 13, 14), days(1406, 1))
        assertEquals(listOf(27), days(1406, 2))
        assertEquals(listOf(4, 14, 15, 25, 26), days(1406, 3))
        assertEquals(listOf(3, 11, 12, 20, 29), days(1406, 5))
        assertEquals(listOf(12), days(1406, 8))
        assertEquals(listOf(21), days(1406, 9))
        assertEquals(listOf(5, 23), days(1406, 10))
        assertEquals(listOf(22, 29), days(1406, 11))
        assertEquals(listOf(8, 9, 29), days(1406, 12))
    }

    @Test
    fun sharedDaysJoinEveryOccasion() {
        val first = PersianHolidays.getHoliday(1405, 1, 1)!!
        assertTrue(first.title.contains("نوروز"))
        assertTrue(first.title.contains("فطر"))
        val khordad14 = PersianHolidays.getHoliday(1405, 3, 14)!!
        assertTrue(khordad14.title.contains("امام خمینی"))
        assertTrue(khordad14.title.contains("غدیر"))
    }

    @Test
    fun forecastYearsAreMarkedAndPublishedYearsAreNot() {
        assertNull(PersianHolidays.getHoliday(1406, 3, 25)!!.description)
        assertFalse(PersianHolidays.isProvisional(1406))
        assertTrue(PersianHolidays.isProvisional(1407))
        assertEquals(PersianHolidays.PROVISIONAL_NOTE, PersianHolidays.getHoliday(1407, 3, 14)!!.description)
        // A solar-only holiday is certain even in a forecast year.
        assertNull(PersianHolidays.getHoliday(1407, 11, 22)!!.description)
    }

    @Test
    fun solarHolidaysRepeatAndTheLeapDayIsNotAHoliday() {
        assertNotNull(PersianHolidays.getHoliday(1410, 1, 1))
        assertNotNull(PersianHolidays.getHoliday(1410, 11, 22))
        assertFalse(PersianHolidays.hasReligiousHolidays(1410))
        assertTrue(PersianHolidays.hasReligiousHolidays(1405))
        // 1403 is a leap year; its 30 Esfand is an ordinary working day.
        assertTrue(JalaliCalendar.isLeapYear(1403))
        assertNull(PersianHolidays.getHoliday(1403, 12, 30))
    }

    @Test
    fun everyListedHolidayIsAValidDate() {
        for (year in PersianHolidays.FIRST_YEAR..PersianHolidays.LAST_YEAR) {
            for (month in 1..12) {
                PersianHolidays.getMonthHolidays(year, month).forEach {
                    assertTrue("$year/$month/${it.day}", JalaliCalendar.isValid(year, month, it.day))
                }
            }
        }
    }

    @Test
    fun nextHolidayIsTheFirstOneAfterTheDay() {
        // From 8 Mehr 1405 the next official holiday is 22 Aban (Fatemeh Zahra).
        val (date, info) = PersianHolidays.nextHoliday(JalaliDate(1405, 7, 8))!!
        assertEquals(JalaliDate(1405, 8, 22), date)
        assertTrue(info.title.contains("فاطمه"))
        // Strictly after: on the holiday itself the following one is returned.
        assertEquals(JalaliDate(1405, 10, 2), PersianHolidays.nextHoliday(JalaliDate(1405, 8, 22))!!.first)
        // Across the new year: after 29 Esfand 1405 comes Nowruz.
        assertEquals(JalaliDate(1406, 1, 1), PersianHolidays.nextHoliday(JalaliDate(1405, 12, 29))!!.first)
        assertNull(PersianHolidays.nextHoliday(JalaliDate(1405, 7, 8), withinDays = 10))
    }
}
