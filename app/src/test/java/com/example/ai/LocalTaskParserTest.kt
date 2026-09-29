package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskPriority
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalTaskParserTest {
    private val today = JalaliDate(1403, 7, 10)
    private fun parse(text: String, default: JalaliDate = today) = LocalTaskParser.parse(text, today, default)

    @Test
    fun persianDigitsAfterSaatAreParsed() {
        val s = parse("فردا ساعت ۴ عصر جلسه با تیم فنی اولویت فوری")
        assertEquals("1403/07/11", s.suggestedDateJalali)
        assertEquals("16:00", s.suggestedTime)
        assertEquals(TaskPriority.URGENT, s.priority)
        assertEquals("جلسه با تیم فنی", s.title)
        assertEquals("کاری", s.category)
        assertTrue(s.hasAlarm)
    }

    @Test
    fun numberWordsAndHalfHours() {
        assertEquals("16:30", parse("ساعت چهار و نیم بعد از ظهر دندانپزشکی").suggestedTime)
        assertEquals("09:15", parse("ساعت نه و ربع صبح تماس با بانک").suggestedTime)
        assertEquals("21:00", parse("ساعت ۹ شب فیلم").suggestedTime)
        assertEquals("00:00", parse("ساعت ۱۲ شب قرص").suggestedTime)
        assertEquals("14:00", parse("۲ بعدازظهر کلاس").suggestedTime)
    }

    @Test
    fun clockTimesKeepMinutes() {
        val s = parse("ساعت ۱۶:۴۵ تحویل پروژه")
        assertEquals("16:45", s.suggestedTime)
        assertEquals("تحویل پروژه", s.title)
    }

    @Test
    fun loneNumbersAreNotTimes() {
        val s = parse("خرید ۲ کیلو نان")
        assertEquals("", s.suggestedTime)
        assertFalse(s.hasAlarm)
        assertEquals("خرید ۲ کیلو نان", s.title)
        assertEquals("خرید", s.category)
    }

    @Test
    fun noTimeMeansNoInventedAlarm() {
        val s = parse("مطالعه فصل سوم")
        assertEquals("", s.suggestedTime)
        assertFalse(s.hasAlarm)
        assertEquals(TaskPriority.MEDIUM, s.priority)
    }

    @Test
    fun timeOfDayWithoutClockTime() {
        assertEquals("09:00", parse("فردا صبح ورزش").suggestedTime)
        assertEquals("20:00", parse("امشب تماس با مادر").suggestedTime)
    }

    @Test
    fun dateWordsAndDefaultDate() {
        val selected = JalaliDate(1403, 8, 1)
        assertEquals("1403/08/01", parse("جلسه با مدیر", default = selected).suggestedDateJalali)
        assertEquals("1403/07/10", parse("امروز جلسه با مدیر", default = selected).suggestedDateJalali)
        val dayAfter = parse("پس‌فردا خرید میوه")
        assertEquals("1403/07/12", dayAfter.suggestedDateJalali)
        assertEquals("خرید میوه", dayAfter.title)
        assertEquals("1403/07/12", parse("پس فردا خرید میوه").suggestedDateJalali)
    }

    @Test
    fun wordsAreMatchedWholeNotInsideOtherWords() {
        // "شب" inside "شبکه" and "مهم" inside "مهمانی" must not be treated as keywords.
        val s = parse("راه‌اندازی شبکه برای مهمانی")
        assertEquals("", s.suggestedTime)
        assertEquals(TaskPriority.MEDIUM, s.priority)
        assertEquals("راه‌اندازی شبکه برای مهمانی", s.title)
    }

    @Test
    fun arabicLettersAreNormalised() {
        val s = parse("ساعت ۱۰ صبح پرداخت قبض مهم") // plain Persian
        val arabic = parse("ساعت ١٠ صبح پرداخت قبض مهم".replace('ی', 'ي'))
        assertEquals(s.suggestedTime, arabic.suggestedTime)
        assertEquals("10:00", s.suggestedTime)
        assertEquals(TaskPriority.HIGH, s.priority)
        assertEquals("مالی", s.category)
    }

    @Test
    fun blankTitleFallsBackToInput() {
        assertEquals("فردا ساعت ۵", parse("فردا ساعت ۵").title)
    }

    @Test
    fun timesUseAsciiDigitsInPersianLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("fa-IR"))
            assertEquals("16:00", parse("ساعت ۴ عصر").suggestedTime)
            assertEquals("16:00", AiOutputSanitizer.time("۱۶:۰۰"))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
