package com.example.util

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import java.time.Instant
import java.time.ZoneId

/**
 * Habits behind the report screen, next to [PeriodReport]: how often tasks are finished by their
 * day, and at which time of day work gets done. Shared by the phone and Windows apps.
 */
object ProductivityInsights {

    /** Parts of the day, by the hour a task was ticked off. */
    enum class Slot(val titleFa: String, private val hours: String) {
        MORNING("صبح", "5 تا 12"),
        NOON("ظهر", "12 تا 16"),
        EVENING("عصر", "16 تا 20"),
        NIGHT("شب", "20 تا 5");

        /** "5 تا 12", in the display digit style. */
        val hoursFa: String get() = PersianText.toPersianDigits(hours)

        companion object {
            fun ofHour(hour: Int): Slot = when (hour) {
                in 5..11 -> MORNING
                in 12..15 -> NOON
                in 16..19 -> EVENING
                else -> NIGHT
            }
        }
    }

    data class Insights(
        /** Done tasks of the period finished on or before their day. */
        val onTime: Int,
        /** Done tasks of the period finished after their day. */
        val late: Int,
        /** Share of [onTime] in percent, or null when nothing with a completion time was done. */
        val onTimeRate: Int?,
        /** Tasks ticked off in the period, per part of the day (every slot present, in order). */
        val slots: Map<Slot, Int>,
        /** The part of the day with the most completions, or null when nothing was done. */
        val bestSlot: Slot?
    )

    fun build(tasks: List<TaskEntity>, today: JalaliDate, days: Int, zone: ZoneId = ZoneId.systemDefault()): Insights {
        val first = today.plusDays(-(days - 1))
        fun completedOn(task: TaskEntity): JalaliDate? = task.completedTimestamp?.let {
            JalaliCalendar.fromLocalDate(Instant.ofEpochMilli(it).atZone(zone).toLocalDate())
        }

        var onTime = 0
        var late = 0
        for (task in PeriodReport.tasksInPeriod(tasks, today, days)) {
            if (!task.isCompleted) continue
            val due = JalaliDate.parse(task.dueDateJalali) ?: continue
            val done = completedOn(task) ?: continue
            if (done <= due) onTime++ else late++
        }

        val slots = Slot.entries.associateWith { 0 }.toMutableMap()
        for (task in tasks) {
            if (!task.isCompleted) continue
            val stamp = task.completedTimestamp ?: continue
            val doneDay = completedOn(task) ?: continue
            if (doneDay < first || doneDay > today) continue
            val slot = Slot.ofHour(Instant.ofEpochMilli(stamp).atZone(zone).hour)
            slots[slot] = slots.getValue(slot) + 1
        }
        val best = slots.entries.filter { it.value > 0 }.maxByOrNull { it.value }?.key

        val measured = onTime + late
        return Insights(
            onTime = onTime,
            late = late,
            onTimeRate = if (measured == 0) null else onTime * 100 / measured,
            slots = slots,
            bestSlot = best
        )
    }

    /** The report as plain text for sharing (messengers, email). */
    fun summaryText(report: PeriodReport.Report, insights: Insights, days: Int, today: JalaliDate): String = buildString {
        appendLine("📊 گزارش عملکرد GMTask")
        appendLine("$days روز اخیر تا ${today.formatDetailed()}")
        appendLine()
        appendLine("✅ انجام‌شده: ${report.completed} از ${report.planned}")
        report.rate?.let { appendLine("📈 نرخ انجام: $it٪") }
        insights.onTimeRate?.let { appendLine("⏱ انجام به‌موقع: $it٪") }
        appendLine("🔥 زنجیره روزهای فعال: ${report.streak} روز")
        if (report.overdue > 0) appendLine("⚠️ عقب‌افتاده: ${report.overdue}")
        report.bestWeekday?.let { appendLine("⭐ پربارترین روز: $it") }
        insights.bestSlot?.let { appendLine("🕘 پربازده‌ترین زمان: ${it.titleFa} (${it.hoursFa})") }
    }.trimEnd().let(PersianText::toPersianDigits)
}
