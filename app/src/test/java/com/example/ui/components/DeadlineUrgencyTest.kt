package com.example.ui.components

import com.example.calendar.withPersianDigits
import com.example.calendar.JalaliDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DeadlineUrgencyTest {
    private val today = JalaliDate(1403, 7, 10)
    private fun at(date: String, time: String?, now: Int, done: Boolean = false) =
        DeadlineUrgency.of(date, time, done, today, now)

    @Test
    fun followsTheClockWithinTheDay() {
        // 14:30 due; the same task must move Normal -> Imminent -> Overdue as time passes.
        assertEquals(DeadlineUrgency.Normal, at("1403/07/10", "14:30", 12 * 60 + 29))
        assertEquals(DeadlineUrgency.Imminent(120), at("1403/07/10", "14:30", 12 * 60 + 30))
        assertEquals(DeadlineUrgency.Imminent(25), at("1403/07/10", "14:30", 14 * 60 + 5))
        assertEquals(DeadlineUrgency.Imminent(0), at("1403/07/10", "14:30", 14 * 60 + 30))
        assertEquals(DeadlineUrgency.Overdue, at("1403/07/10", "14:30", 14 * 60 + 31))
    }

    @Test
    fun otherDaysCompletedAndUntimedTasks() {
        assertEquals(DeadlineUrgency.Overdue, at("1403/07/09", "23:59", 0))
        assertEquals(DeadlineUrgency.Normal, at("1403/07/11", "00:10", 23 * 60))
        assertEquals(DeadlineUrgency.Normal, at("1403/07/09", "10:00", 0, done = true))
        assertEquals(DeadlineUrgency.Normal, at("1403/07/09", null, 0))
        assertEquals(DeadlineUrgency.Normal, at("garbage", "10:00", 0))
        // Stored with Persian digits by an old version: still understood.
        assertEquals(DeadlineUrgency.Overdue, at("1403/07/10", "۰۹:۰۰", 10 * 60))
    }

    @Test
    fun labelsUseLatinDigitsByDefault() {
        assertEquals("14:30 (1 ساعت و 30 دقیقه مانده)", DeadlineUrgency.label("14:30", DeadlineUrgency.Imminent(90)))
    }

    @Test
    fun labelsUsePersianDigitsAndExactRemainingTime() = withPersianDigits {
        assertEquals("۱۴:۳۰", DeadlineUrgency.label("14:30", DeadlineUrgency.Normal))
        assertEquals("۱۴:۳۰ (گذشته از موعد)", DeadlineUrgency.label("14:30", DeadlineUrgency.Overdue))
        assertEquals("۱۴:۳۰ (۲۵ دقیقه مانده)", DeadlineUrgency.label("14:30", DeadlineUrgency.Imminent(25)))
        assertEquals("۱۴:۳۰ (۱ ساعت و ۳۰ دقیقه مانده)", DeadlineUrgency.label("14:30", DeadlineUrgency.Imminent(90)))
        assertEquals("۱۴:۳۰ (۲ ساعت مانده)", DeadlineUrgency.label("14:30", DeadlineUrgency.Imminent(120)))
        assertEquals("۱۴:۳۰ (همین حالا)", DeadlineUrgency.label("14:30", DeadlineUrgency.Imminent(0)))
    }
}
