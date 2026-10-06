package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickAddDetectorTest {
    private val today = JalaliDate(1405, 7, 10)

    @Test
    fun findsDateTimeAndPriorityAndCleansTheTitle() {
        val d = QuickAddDetector.detect("جلسه با تیم فردا ساعت ۱۰ فوری", today, today)!!
        assertEquals("جلسه با تیم", d.title)
        assertEquals(today.plusDays(1), d.date)
        assertEquals("10:00", d.time)
        assertEquals(TaskPriority.URGENT, d.priority)
        assertEquals("کاری", d.category)
        assertEquals("فردا · 10:00 · فوری و حیاتی · کاری", d.summaryFa(today))
    }

    @Test
    fun timeOfDayAloneIsEnough() {
        val d = QuickAddDetector.detect("خرید نان عصر", today, today)!!
        assertEquals("خرید نان", d.title)
        assertNull(d.date)
        assertEquals("17:00", d.time)
    }

    @Test
    fun nothingToSuggest() {
        assertNull(QuickAddDetector.detect("", today, today))
        assertNull(QuickAddDetector.detect("مطالعه کتاب", today, today))
        // The date already chosen in the form is not news.
        assertNull(QuickAddDetector.detect("مطالعه امروز", today, today))
        // Only scheduling words: no title would be left.
        assertNull(QuickAddDetector.detect("فردا ساعت ۹", today, today))
    }
}
