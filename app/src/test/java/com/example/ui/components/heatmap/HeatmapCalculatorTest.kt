package com.example.ui.components.heatmap

import com.example.calendar.withPersianDigits
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapCalculatorTest {
    /** A Saturday, so `saturday.plusDays(n)` is weekday index n. */
    private val saturday = JalaliDate(1403, 7, 10).let { it.plusDays(-it.dayOfWeek()) }

    private var nextId = 1L
    private fun task(
        day: Int,
        time: String?,
        completed: Boolean = false,
        priority: TaskPriority = TaskPriority.MEDIUM,
        date: String = saturday.plusDays(day).formatNumeric(false)
    ) = TaskEntity(
        id = nextId++, title = "t", dueDateJalali = date, dueTime = time,
        isCompleted = completed, priority = priority
    )

    private fun HeatmapSummary.count(day: Int, slot: Int) = cell(HeatmapCalculator.cellKey(day, slot))!!.totalCount

    @Test
    fun noTasksMeansEmptyGridAndNoInsights() {
        val s = HeatmapCalculator.build(emptyList(), HeatmapFilter.ALL)
        assertEquals(7, s.rows.size)
        assertTrue(s.rows.all { it.size == 7 })
        assertEquals(0, s.placedCount) // no simulated baseline
        assertNull(s.insights)
    }

    @Test
    fun tasksArePlacedByWeekdayAndHour() {
        val s = HeatmapCalculator.build(
            listOf(task(0, "08:00"), task(0, "09:59"), task(2, "16:30"), task(6, "21:15")),
            HeatmapFilter.ALL
        )
        assertEquals(2, s.count(0, 0))
        assertEquals(1, s.count(2, 4))
        assertEquals(1, s.count(6, 6))
        assertEquals(4, s.placedCount)
    }

    @Test
    fun untimedAndOffGridTasksAreNotSpreadAcrossSlots() {
        val s = HeatmapCalculator.build(
            listOf(task(1, null), task(1, "07:00"), task(1, "22:00"), task(1, "10:00", date = "bad")),
            HeatmapFilter.ALL
        )
        assertEquals(0, s.placedCount) // previously the untimed task was counted in all 7 slots
        assertEquals(4, s.unplacedCount)
        assertNull(s.insights)
    }

    @Test
    fun persianDigitTimesAreAccepted() {
        val s = HeatmapCalculator.build(listOf(task(3, "۱۴:۰۰")), HeatmapFilter.ALL)
        assertEquals(1, s.count(3, 3))
    }

    @Test
    fun filtersRestrictCells() {
        val tasks = listOf(
            task(0, "10:00", completed = true),
            task(0, "10:30", priority = TaskPriority.URGENT),
            task(0, "11:00", priority = TaskPriority.HIGH, completed = true)
        )
        assertEquals(3, HeatmapCalculator.build(tasks, HeatmapFilter.ALL).count(0, 1))
        assertEquals(2, HeatmapCalculator.build(tasks, HeatmapFilter.COMPLETED).count(0, 1))
        assertEquals(2, HeatmapCalculator.build(tasks, HeatmapFilter.HIGH_PRIORITY).count(0, 1))
    }

    @Test
    fun peaksNeedAtLeastTwoTasksNearTheMaximum() {
        val single = HeatmapCalculator.build(listOf(task(0, "08:00")), HeatmapFilter.ALL)
        assertFalse(single.cells.any { it.isPeak })

        val tasks = List(4) { task(1, "10:00") } + List(3) { task(2, "10:00") } + task(3, "10:00")
        val s = HeatmapCalculator.build(tasks, HeatmapFilter.ALL)
        val peaks = s.cells.filter { it.isPeak }.map { it.dayIndex to it.slot.id }
        assertEquals(listOf(1 to 1, 2 to 1), peaks) // 4 and 3 are >= 75% of 4; 1 is not
        assertTrue(s.cells.filter { it.isPeak }.all { it.intensity == 4 })
        assertEquals(1, s.cell(HeatmapCalculator.cellKey(3, 1))!!.intensity)
    }

    @Test
    fun insightsAreComputedFromRealData() {
        val tasks = listOf(
            task(0, "08:00", completed = true),
            task(0, "16:00"),
            task(4, "16:00", completed = true),
            task(4, "16:30", completed = true),
            task(4, "17:00")
        )
        val insights = HeatmapCalculator.build(tasks, HeatmapFilter.ALL).insights
        assertNotNull(insights)
        insights!!
        assertEquals(4, insights.peakSlot.id) // 16–18 holds 4 of 5 tasks
        assertEquals(4, insights.peakDay.index) // Wednesday: 2 completed
        assertEquals(2, insights.peakDayCompleted)
        assertEquals(60, insights.completionPercent) // 3 of 5, not clamped to 40–98
    }

    @Test
    fun completionIgnoresTheCompletedFilter() {
        val tasks = listOf(task(0, "08:00", completed = true), task(0, "09:00"))
        val insights = HeatmapCalculator.build(tasks, HeatmapFilter.COMPLETED).insights!!
        assertEquals(50, insights.completionPercent)
    }

    @Test
    fun peakDayFallsBackToTotalWhenNothingIsCompleted() {
        val tasks = listOf(task(2, "08:00"), task(5, "08:00"), task(5, "12:00"))
        val insights = HeatmapCalculator.build(tasks, HeatmapFilter.ALL).insights!!
        assertEquals(5, insights.peakDay.index)
        assertEquals(0, insights.peakDayCompleted)
        assertEquals(0, insights.completionPercent)
    }

    @Test
    fun slotLabelsFollowTheDigitSetting() {
        assertEquals("08-10", HeatmapCalculator.SLOTS[0].label)
        assertEquals("20:00 تا 22:00", HeatmapCalculator.SLOTS[6].rangeFa)
        withPersianDigits {
            assertEquals("۰۸-۱۰", HeatmapCalculator.SLOTS[0].label)
            assertEquals("۲۰:۰۰ تا ۲۲:۰۰", HeatmapCalculator.SLOTS[6].rangeFa)
        }
    }
}
