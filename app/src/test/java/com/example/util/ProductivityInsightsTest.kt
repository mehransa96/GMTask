package com.example.util

import com.example.calendar.withPersianDigits
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset

class ProductivityInsightsTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val today = JalaliDate(1405, 7, 10)

    /** Epoch millis of [daysAgo] days before today at [hour]:00 UTC. */
    private fun at(daysAgo: Int, hour: Int): Long =
        (today.plusDays(-daysAgo).toLocalDate().toEpochDay() * 86_400L + hour * 3600L) * 1000L

    private fun task(dueDaysAgo: Int, doneDaysAgo: Int?, hour: Int = 10) = TaskEntity(
        title = "t",
        dueDateJalali = today.plusDays(-dueDaysAgo).formatNumeric(false),
        isCompleted = doneDaysAgo != null,
        completedTimestamp = doneDaysAgo?.let { at(it, hour) }
    )

    @Test
    fun onTimeCountsTasksFinishedByTheirDay() {
        val tasks = listOf(
            task(2, 2), // on the day
            task(1, 3), // early
            task(3, 1), // two days late
            task(0, null), // open: not measured
            task(20, 0) // due before the period: not measured
        )
        val i = ProductivityInsights.build(tasks, today, 7, zone)
        assertEquals(2, i.onTime)
        assertEquals(1, i.late)
        assertEquals(66, i.onTimeRate)
    }

    @Test
    fun slotsFollowTheHourOfCompletion() {
        val tasks = listOf(task(0, 0, 8), task(1, 1, 9), task(0, 0, 13), task(2, 2, 22), task(3, 3, 3), task(9, 9, 8))
        val i = ProductivityInsights.build(tasks, today, 7, zone)
        assertEquals(2, i.slots[ProductivityInsights.Slot.MORNING])
        assertEquals(1, i.slots[ProductivityInsights.Slot.NOON])
        assertEquals(0, i.slots[ProductivityInsights.Slot.EVENING])
        assertEquals(2, i.slots[ProductivityInsights.Slot.NIGHT])
        assertEquals(ProductivityInsights.Slot.entries, i.slots.keys.toList())
        // A tie keeps the earlier part of the day.
        assertEquals(ProductivityInsights.Slot.MORNING, i.bestSlot)
    }

    @Test
    fun emptyPeriodHasNoRateAndNoBestSlot() {
        val i = ProductivityInsights.build(listOf(task(1, null)), today, 7, zone)
        assertNull(i.onTimeRate)
        assertNull(i.bestSlot)
    }

    @Test
    fun summaryTextFollowsTheDigitSettingAndSkipsMissingFigures() {
        val tasks = listOf(task(0, 0, 9), task(1, null))
        val report = PeriodReport.build(tasks, today, 7)
        val text = ProductivityInsights.summaryText(report, ProductivityInsights.build(tasks, today, 7, zone), 7, today)
        assertTrue(text, text.contains("انجام‌شده: 1 از 2"))
        assertTrue(text, text.contains("پربازده‌ترین زمان: صبح (5 تا 12)"))
        assertTrue(text, text.none { it in '۰'..'۹' })
        val persian = withPersianDigits { ProductivityInsights.summaryText(report, ProductivityInsights.build(tasks, today, 7, zone), 7, today) }
        assertTrue(persian, persian.contains("انجام‌شده: ۱ از ۲"))
        assertTrue(persian, persian.none { it in '0'..'9' })
    }
}
