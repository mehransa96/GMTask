package com.example.ui.components.heatmap

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.worker.ReminderTime

/** A two-hour window of the day shown as one heatmap column. */
data class HeatmapTimeSlot(
    val id: Int,
    val startHour: Int,
    val endHour: Int,
    val titleFa: String
) {
    /** "۰۸-۱۰" */
    val label: String get() = PersianText.toPersianDigits("%02d-%02d".format(java.util.Locale.ROOT, startHour, endHour))

    /** "۰۸:۰۰ تا ۱۰:۰۰" */
    val rangeFa: String
        get() = PersianText.toPersianDigits(
            "%02d:00 تا %02d:00".format(java.util.Locale.ROOT, startHour, endHour)
        )
}

/** A heatmap row; [index] follows [JalaliDate.dayOfWeek] (Saturday = 0 … Friday = 6). */
data class HeatmapDay(val index: Int, val nameFa: String)

enum class HeatmapFilter(val titleFa: String) {
    ALL("همه وظایف"),
    COMPLETED("تکمیل‌شده‌ها"),
    HIGH_PRIORITY("اولویت بالا و فوری")
}

data class HeatmapCell(
    val dayIndex: Int,
    val slot: HeatmapTimeSlot,
    val tasks: List<TaskEntity>,
    /** 0 (empty) … 4 (busiest). */
    val intensity: Int,
    val isPeak: Boolean
) {
    val totalCount: Int get() = tasks.size
    val completedCount: Int get() = tasks.count { it.isCompleted }
    val highPriorityCount: Int get() = tasks.count { it.isHighPriority() }
    val key: Int get() = HeatmapCalculator.cellKey(dayIndex, slot.id)
}

/**
 * Derived facts about the user's week. Every field is null when there is not enough data:
 * the UI shows an empty state instead of made-up numbers.
 */
data class PeakInsights(
    /** The slot with the most tasks across the week. */
    val peakSlot: HeatmapTimeSlot,
    /** The day with the most completed tasks (by total tasks when nothing is completed yet). */
    val peakDay: HeatmapDay,
    val peakDayCompleted: Int,
    /** Share of all scheduled tasks that are completed, 0–100. */
    val completionPercent: Int
)

data class HeatmapSummary(
    /** 7 rows (days) × 7 columns (slots). */
    val rows: List<List<HeatmapCell>>,
    /** Tasks that match the filter but have no time, a time outside the grid, or a bad date. */
    val unplacedCount: Int,
    val insights: PeakInsights?
) {
    val cells: List<HeatmapCell> get() = rows.flatten()
    val placedCount: Int get() = cells.sumOf { it.totalCount }
    fun cell(key: Int): HeatmapCell? = cells.firstOrNull { it.key == key }
}

/**
 * Places tasks on a week × time-of-day grid by due date and due time.
 *
 * Only real tasks are counted. Earlier versions padded sparse data with a "baseline" pattern,
 * counted an untimed task in every slot of its day, and clamped the score to 40–98%.
 */
object HeatmapCalculator {

    val SLOTS = listOf(
        HeatmapTimeSlot(0, 8, 10, "صبح زود"),
        HeatmapTimeSlot(1, 10, 12, "اوج صبح"),
        HeatmapTimeSlot(2, 12, 14, "ظهر"),
        HeatmapTimeSlot(3, 14, 16, "بعدازظهر"),
        HeatmapTimeSlot(4, 16, 18, "عصر"),
        HeatmapTimeSlot(5, 18, 20, "غروب"),
        HeatmapTimeSlot(6, 20, 22, "شب")
    )

    val DAYS = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه")
        .mapIndexed { i, name -> HeatmapDay(i, name) }

    fun cellKey(dayIndex: Int, slotId: Int): Int = dayIndex * SLOTS.size + slotId

    fun build(tasks: List<TaskEntity>, filter: HeatmapFilter): HeatmapSummary {
        val placements = tasks.map { it to placementOf(it) }
        val filtered = placements.filter { (task, _) ->
            when (filter) {
                HeatmapFilter.ALL -> true
                HeatmapFilter.COMPLETED -> task.isCompleted
                HeatmapFilter.HIGH_PRIORITY -> task.isHighPriority()
            }
        }
        val byCell = filtered.mapNotNull { (task, key) -> key?.let { it to task } }
            .groupBy({ it.first }, { it.second })

        val maxCount = byCell.values.maxOfOrNull { it.size } ?: 0
        val peakThreshold = maxCount * 0.75
        val rows = DAYS.map { day ->
            SLOTS.map { slot ->
                val cellTasks = byCell[cellKey(day.index, slot.id)].orEmpty()
                val isPeak = cellTasks.size >= 2 && cellTasks.size >= peakThreshold
                HeatmapCell(
                    dayIndex = day.index,
                    slot = slot,
                    tasks = cellTasks,
                    intensity = if (isPeak) 4 else intensityOf(cellTasks.size),
                    isPeak = isPeak
                )
            }
        }

        // Completion is measured over every placed task, whatever the filter, so the
        // "completed" filter does not report a meaningless 100%.
        val allPlaced = placements.filter { it.second != null }.map { it.first }
        return HeatmapSummary(
            rows = rows,
            unplacedCount = filtered.count { it.second == null },
            insights = insightsFor(rows, allPlaced)
        )
    }

    fun intensityOf(count: Int): Int = when {
        count <= 0 -> 0
        count <= 2 -> 1
        count <= 4 -> 2
        count <= 6 -> 3
        else -> 4
    }

    /** The cell key for [task], or null when it has no valid date or its time is off the grid. */
    fun placementOf(task: TaskEntity): Int? {
        val date = JalaliDate.parse(task.dueDateJalali) ?: return null
        val time = ReminderTime.parseTime(task.dueTime) ?: return null
        val slot = SLOTS.firstOrNull { time.hour >= it.startHour && time.hour < it.endHour } ?: return null
        return cellKey(date.dayOfWeek(), slot.id)
    }

    private fun insightsFor(rows: List<List<HeatmapCell>>, allPlaced: List<TaskEntity>): PeakInsights? {
        val cells = rows.flatten()
        if (cells.all { it.totalCount == 0 }) return null

        // Ties go to the earlier slot / day.
        val peakSlot = SLOTS.maxWith(compareBy<HeatmapTimeSlot> { slot ->
            cells.filter { it.slot.id == slot.id }.sumOf { it.totalCount }
        }.thenByDescending { it.id })

        val dayStats = rows.mapIndexed { i, row -> Triple(i, row.sumOf { it.completedCount }, row.sumOf { it.totalCount }) }
        val best = dayStats.maxWith(compareBy<Triple<Int, Int, Int>> { it.second }.thenBy { it.third }.thenByDescending { it.first })

        val completion = if (allPlaced.isEmpty()) 0 else allPlaced.count { it.isCompleted } * 100 / allPlaced.size
        return PeakInsights(
            peakSlot = peakSlot,
            peakDay = DAYS[best.first],
            peakDayCompleted = best.second,
            completionPercent = completion
        )
    }
}

private fun TaskEntity.isHighPriority() = priority == TaskPriority.HIGH || priority == TaskPriority.URGENT
