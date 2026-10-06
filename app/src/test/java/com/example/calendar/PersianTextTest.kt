package com.example.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianTextTest {

    @Test
    fun displayDigitsAreLatinByDefault() {
        assertFalse(PersianText.usePersianDigits)
        assertEquals("1403/07/06", PersianText.toPersianDigits("1403/07/06"))
        assertEquals("1403/07/06", PersianText.toPersianDigits("۱۴۰۳/۰۷/۰۶"))
    }

    @Test
    fun persianDigitSettingConvertsTheOtherWay() = withPersianDigits {
        assertEquals("۱۴۰۳/۰۷/۰۶", PersianText.toPersianDigits("1403/07/06"))
        assertEquals("۱۴۰۳", PersianText.toPersianDigits("١٤٠٣".let(PersianText::toLatinDigits)))
    }

    @Test
    fun digitConversion() {
        assertEquals("۱۴۰۳/۰۷/۰۶", PersianText.persianDigitsAlways("1403/07/06"))
        assertEquals("1403", PersianText.toLatinDigits("۱۴۰۳"))
        assertEquals("1403", PersianText.toLatinDigits("١٤٠٣"))
    }

    @Test
    fun arabicLettersAreFoldedToPersian() {
        assertEquals("کتاب یکی", PersianText.normalizeForSearch("كتاب يكي"))
    }

    @Test
    fun searchIgnoresHalfSpaceAndDiacritics() {
        assertTrue(PersianText.matchesSearch("می‌خواهم کتاب بخرم", "میخواهم"))
        assertTrue(PersianText.matchesSearch("می‌خواهم کتاب بخرم", "می خواهم"))
        assertTrue(PersianText.matchesSearch("جلسهٔ هفتگی", "جلسه"))
        assertTrue(PersianText.matchesSearch("Meeting با تیم", "meeting"))
        assertTrue(PersianText.matchesSearch("قسط ۳", "3"))
        assertTrue(PersianText.matchesSearch("anything", "   "))
        assertFalse(PersianText.matchesSearch("خرید نان", "شیر"))
    }
}
