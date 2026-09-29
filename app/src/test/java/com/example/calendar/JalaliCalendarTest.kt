package com.example.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JalaliCalendarTest {

    /** Reference Nowruz dates (1 Farvardin) from the official Iranian calendar. */
    private val nowruz = mapOf(
        1354 to LocalDate.of(1975, 3, 21),
        1370 to LocalDate.of(1991, 3, 21),
        1371 to LocalDate.of(1992, 3, 21), // 1370 is leap, so 1371 starts a day "late"
        1379 to LocalDate.of(2000, 3, 20),
        1395 to LocalDate.of(2016, 3, 20),
        1399 to LocalDate.of(2020, 3, 20),
        1400 to LocalDate.of(2021, 3, 21),
        1402 to LocalDate.of(2023, 3, 21),
        1403 to LocalDate.of(2024, 3, 20),
        1404 to LocalDate.of(2025, 3, 21),
        1405 to LocalDate.of(2026, 3, 21),
        1408 to LocalDate.of(2029, 3, 20),
        1409 to LocalDate.of(2030, 3, 21)
    )

    @Test
    fun nowruzMatchesReferenceDates() {
        nowruz.forEach { (jy, g) ->
            assertEquals("Nowruz $jy", JalaliDate(jy, 1, 1), JalaliCalendar.fromLocalDate(g))
            assertEquals("Nowruz $jy", g, JalaliDate(jy, 1, 1).toLocalDate())
        }
    }

    @Test
    fun leapYearsFollowOfficialCalendar() {
        val leapYears = setOf(1370, 1375, 1379, 1383, 1387, 1391, 1395, 1399, 1403, 1408, 1412, 1416)
        for (year in 1370..1416) {
            assertEquals("year $year", year in leapYears, JalaliCalendar.isLeapYear(year))
        }
        // 1403 -> 1408 is a five year gap: 1407 must NOT be leap.
        assertFalse(JalaliCalendar.isLeapYear(1407))
        assertEquals(30, JalaliCalendar.getDaysInMonth(1403, 12))
        assertEquals(29, JalaliCalendar.getDaysInMonth(1404, 12))
    }

    @Test
    fun esfand30OfLeapYearIsDayBeforeNowruz() {
        assertEquals(LocalDate.of(2025, 3, 20), JalaliDate(1403, 12, 30).toLocalDate())
        assertEquals(JalaliDate(1404, 1, 1), JalaliDate(1403, 12, 30).plusDays(1))
        assertEquals(JalaliDate(1403, 12, 30), JalaliDate(1404, 1, 1).plusDays(-1))
        assertEquals(JalaliDate(1402, 12, 29), JalaliDate(1403, 1, 1).plusDays(-1))
    }

    @Test
    fun roundTripsEveryDayOverThirtyYears() {
        var date = LocalDate.of(1990, 1, 1)
        val end = LocalDate.of(2031, 1, 1)
        var previous: JalaliDate? = null
        while (date.isBefore(end)) {
            val j = JalaliCalendar.fromLocalDate(date)
            assertTrue("valid $j", j.isValid())
            assertEquals(date, j.toLocalDate())
            previous?.let { assertEquals(it.plusDays(1), j) }
            previous = j
            date = date.plusDays(1)
        }
    }

    @Test
    fun dayOfWeekUsesIranianWeek() {
        assertEquals(4, JalaliCalendar.getDayOfWeek(1403, 1, 1)) // Wednesday
        assertEquals("چهارشنبه", JalaliDate(1403, 1, 1).getDayOfWeekName())
        assertEquals(6, JalaliCalendar.getDayOfWeek(1404, 1, 1)) // Friday 2025-03-21
        assertEquals(0, JalaliCalendar.getDayOfWeek(1405, 1, 1)) // Saturday 2026-03-21
    }

    @Test
    fun knownDateInIran() {
        assertEquals(JalaliDate(1405, 7, 7), JalaliCalendar.gregorianToJalali(2026, 9, 29))
        val g = JalaliCalendar.jalaliToGregorian(1405, 7, 7)
        assertEquals(GregorianDate(2026, 9, 29), g)
    }

    @Test
    fun parseValidatesAndAcceptsPersianDigits() {
        assertEquals(JalaliDate(1403, 7, 6), JalaliDate.parse("۱۴۰۳/۰۷/۰۶"))
        assertEquals(JalaliDate(1403, 7, 6), JalaliDate.parse("١٤٠٣/٠٧/٠٦"))
        assertEquals(JalaliDate(1403, 7, 6), JalaliDate.parse(" 1403/7/6 "))
        assertNull(JalaliDate.parse("1403/13/01"))
        assertNull(JalaliDate.parse("1403/07/31")) // Mehr has 30 days
        assertNull(JalaliDate.parse("1402/12/30")) // 1402 is not leap
        assertNull(JalaliDate.parse("1403-07-06"))
        assertNull(JalaliDate.parse(""))
        assertNull(JalaliDate.parse(null))
    }

    @Test
    fun plusMonthsClampsAndCrossesYears() {
        assertEquals(JalaliDate(1403, 7, 30), JalaliDate(1403, 6, 31).plusMonths(1))
        assertEquals(JalaliDate(1404, 1, 15), JalaliDate(1403, 12, 15).plusMonths(1))
        assertEquals(JalaliDate(1404, 12, 29), JalaliDate(1403, 12, 30).plusMonths(12))
        assertEquals(JalaliDate(1402, 12, 29), JalaliDate(1403, 1, 29).plusMonths(-1))
    }

    @Test
    fun ordering() {
        assertTrue(JalaliDate(1403, 12, 30) < JalaliDate(1404, 1, 1))
        assertTrue(JalaliDate(1403, 2, 1) > JalaliDate(1403, 1, 31))
    }
}
