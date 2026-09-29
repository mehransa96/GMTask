package com.example.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthLayoutTest {
    @Test
    fun everyWeekHasSevenCellsAndEveryDayAppearsOnce() {
        for (year in 1402..1405) for (month in 1..12) {
            val weeks = MonthLayout.weeks(year, month)
            assertTrue(weeks.all { it.size == 7 })
            assertEquals((1..JalaliCalendar.getDaysInMonth(year, month)).toList(), weeks.flatten().filterNotNull())
            val firstDayColumn = weeks.first().indexOf(1)
            assertEquals(JalaliCalendar.getDayOfWeek(year, month, 1), firstDayColumn)
        }
    }

    @Test
    fun someMonthsNeedSixRows() {
        // A 31-day month starting on Thursday or Friday spans six weeks; the old fixed-height
        // grids (240dp / 220dp) could only show about five and a half.
        val sixRowMonths = (1400..1410).flatMap { y -> (1..12).map { m -> y to m } }
            .filter { (y, m) -> MonthLayout.weeks(y, m).size == 6 }
        assertTrue(sixRowMonths.isNotEmpty())
        sixRowMonths.forEach { (y, m) ->
            assertTrue(JalaliCalendar.getDayOfWeek(y, m, 1) + JalaliCalendar.getDaysInMonth(y, m) > 35)
        }
    }

    @Test
    fun paddingIsNull() {
        val weeks = MonthLayout.weeks(1403, 1)
        val lead = JalaliCalendar.getDayOfWeek(1403, 1, 1)
        (0 until lead).forEach { assertNull(weeks.first()[it]) }
        val lastWeek = weeks.last()
        val lastDayIndex = lastWeek.indexOf(JalaliCalendar.getDaysInMonth(1403, 1))
        (lastDayIndex + 1 until 7).forEach { assertNull(lastWeek[it]) }
    }
}
