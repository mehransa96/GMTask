package com.example.calendar

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateConverterTest {

    private fun success(result: DateConverter.Result): DateConverter.Converted {
        assertTrue("expected success but was $result", result is DateConverter.Result.Success)
        return (result as DateConverter.Result.Success).value
    }

    private fun error(result: DateConverter.Result): String {
        assertTrue("expected an error but was $result", result is DateConverter.Result.Error)
        return (result as DateConverter.Result.Error).messageFa
    }

    @Test
    fun jalaliToGregorianKnownDates() {
        assertEquals(LocalDate.of(2026, 3, 21), success(DateConverter.fromJalali("1405", "1", "1")).gregorian)
        assertEquals(LocalDate.of(2026, 9, 30), success(DateConverter.fromJalali("1405", "7", "8")).gregorian)
        assertEquals(LocalDate.of(2025, 3, 20), success(DateConverter.fromJalali("1403", "12", "30")).gregorian)
    }

    @Test
    fun gregorianToJalaliKnownDates() {
        assertEquals(JalaliDate(1405, 7, 8), success(DateConverter.fromGregorian("2026", "9", "30")).jalali)
        assertEquals(JalaliDate(1404, 1, 1), success(DateConverter.fromGregorian("2025", "3", "21")).jalali)
        assertEquals(JalaliDate(1402, 12, 10), success(DateConverter.fromGregorian("2024", "2", "29")).jalali)
    }

    @Test
    fun persianDigitsAndSpacesAreAccepted() {
        assertEquals(LocalDate.of(2026, 3, 21), success(DateConverter.fromJalali(" ۱۴۰۵ ", "۱", "۰۱")).gregorian)
        assertEquals(JalaliDate(1405, 7, 8), success(DateConverter.fromGregorian("۲۰۲۶", "۹", "۳۰")).jalali)
    }

    @Test
    fun roundTripOverSeveralYears() {
        var date = LocalDate.of(2020, 1, 1)
        while (date.year < 2031) {
            val jalali = success(DateConverter.fromGregorian("${date.year}", "${date.monthValue}", "${date.dayOfMonth}")).jalali
            val back = success(DateConverter.fromJalali("${jalali.year}", "${jalali.month}", "${jalali.day}")).gregorian
            assertEquals(date, back)
            date = date.plusDays(1)
        }
    }

    @Test
    fun invalidInputGivesPersianMessages() {
        assertTrue(error(DateConverter.fromJalali("", "1", "1")).contains("سال"))
        assertTrue(error(DateConverter.fromJalali("1405", "13", "1")).contains("12"))
        // 1405 is not a leap year: Esfand has 29 days.
        assertTrue(error(DateConverter.fromJalali("1405", "12", "30")).contains("29"))
        assertTrue(error(DateConverter.fromJalali("1405", "7", "31")).contains("30"))
        assertTrue(error(DateConverter.fromGregorian("2026", "2", "29")).contains("28"))
        assertTrue(error(DateConverter.fromGregorian("2026", "0", "1")).contains("ماه"))
        assertTrue(error(DateConverter.fromGregorian("99999", "1", "1")).contains("سال"))
        assertTrue(error(DateConverter.fromJalali("abc", "1", "1")).contains("عدد"))
    }

    @Test
    fun yearRangesStayInsideTheAlgorithm() {
        success(DateConverter.fromGregorian("${DateConverter.GREGORIAN_YEARS.first}", "1", "1"))
        success(DateConverter.fromGregorian("${DateConverter.GREGORIAN_YEARS.last}", "12", "31"))
        success(DateConverter.fromJalali("${DateConverter.JALALI_YEARS.last}", "12", "29"))
    }

    @Test
    fun formattingAndRelativeDays() {
        val date = LocalDate.of(2026, 9, 30)
        assertEquals("30 سپتامبر 2026", DateConverter.formatGregorianFa(date))
        assertEquals("Wednesday, 30 September 2026", DateConverter.formatGregorianEn(date))
        val today = JalaliDate(1405, 7, 8)
        assertEquals("امروز", DateConverter.relativeToToday(today, today))
        assertEquals("فردا", DateConverter.relativeToToday(JalaliDate(1405, 7, 9), today))
        assertEquals("دیروز", DateConverter.relativeToToday(JalaliDate(1405, 7, 7), today))
        assertEquals("10 روز دیگر", DateConverter.relativeToToday(JalaliDate(1405, 7, 18), today))
        assertEquals("3 روز پیش", DateConverter.relativeToToday(JalaliDate(1405, 7, 5), today))
        assertEquals("سپتامبر – اکتبر 2026", DateConverter.gregorianSpanOfJalaliMonth(1405, 7))
        assertEquals("دسامبر 2026 – ژانویه 2027", DateConverter.gregorianSpanOfJalaliMonth(1405, 10))
        withPersianDigits { assertEquals("۳۰ سپتامبر ۲۰۲۶", DateConverter.formatGregorianFa(date)) }
    }
}
