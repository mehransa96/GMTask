package com.example.util

import com.example.calendar.withPersianDigits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTimerTest {
    @Test
    fun runsPausesAndResumesOnWallClockTime() {
        var t = FocusTimer.ofMinutes(25)
        assertEquals(25 * 60_000L, t.remainingMs(0))
        t = t.start(1_000)
        assertTrue(t.isRunning)
        assertEquals(25 * 60_000L - 60_000L, t.remainingMs(61_000))
        t = t.pause(61_000)
        assertFalse(t.isRunning)
        // Paused time does not count.
        assertEquals(24 * 60_000L, t.remainingMs(10_000_000))
        t = t.start(100_000)
        assertEquals(0L, t.remainingMs(100_000 + 24 * 60_000L))
        assertTrue(t.isFinished(100_000 + 30 * 60_000L))
        assertEquals(1f, t.progress(100_000 + 30 * 60_000L))
        // A finished timer does not restart; reset does.
        assertEquals(t, t.start(200_000_000))
        assertEquals(FocusTimer.ofMinutes(25), t.reset())
    }

    @Test
    fun formatsInLatinDigitsByDefault() {
        assertEquals("25:00", FocusTimer.formatFa(25 * 60_000L))
        assertEquals("1:00:00", FocusTimer.formatFa(3_600_000L))
    }

    @Test
    fun formatsInPersianDigits() = withPersianDigits {
        assertEquals("۲۵:۰۰", FocusTimer.formatFa(25 * 60_000L))
        assertEquals("۰۰:۰۱", FocusTimer.formatFa(1))
        assertEquals("۱:۰۰:۰۰", FocusTimer.formatFa(3_600_000L))
    }
}
