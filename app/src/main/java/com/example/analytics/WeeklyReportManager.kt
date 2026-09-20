package com.example.analytics

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority

data class DayReport(
    val dayName: String,
    val shortName: String,
    val completedCount: Int,
    val isToday: Boolean
)

data class WeeklyStats(
    val totalTasks: Int,
    val completedTasks: Int,
    val pendingTasks: Int,
    val completionRatePercent: Int,
    val days: List<DayReport>,
    val mostProductiveDay: String,
    val priorityBreakdown: Map<TaskPriority, Int>,
    val categoryBreakdown: Map<String, Int>,
    val feedbackMessage: String
)

object WeeklyReportManager {

    fun calculateWeeklyStats(tasks: List<TaskEntity>): WeeklyStats {
        val today = JalaliCalendar.now()
        val todayWeekdayIndex = JalaliCalendar.getDayOfWeekIndex(today) // 0..6 (شنبه..جمعه)

        // Find Saturday of this week
        val (gy, gm, gd) = JalaliCalendar.jalaliToGregorian(today.year, today.month, today.day)
        val cal = java.util.Calendar.getInstance().apply {
            set(gy, gm - 1, gd, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            // Subtract days back to Saturday
            add(java.util.Calendar.DAY_OF_YEAR, -todayWeekdayIndex)
        }
        val startOfWeekMillis = cal.timeInMillis
        val endOfWeekMillis = startOfWeekMillis + 7 * 24 * 3600 * 1000L

        // Daily completed count for each of the 7 days (شنبه تا جمعه)
        val dayCounts = IntArray(7)

        for (task in tasks) {
            val compTime = task.completedAtTimestamp
            if (task.isCompleted && compTime != null && compTime in startOfWeekMillis until endOfWeekMillis) {
                val jDate = JalaliCalendar.fromEpochMillis(compTime)
                val dayIdx = JalaliCalendar.getDayOfWeekIndex(jDate)
                if (dayIdx in 0..6) {
                    dayCounts[dayIdx]++
                }
            }
        }

        val dayReports = (0..6).map { idx ->
            DayReport(
                dayName = JalaliCalendar.WEEKDAY_NAMES[idx],
                shortName = JalaliCalendar.SHORT_WEEKDAY_NAMES[idx],
                completedCount = dayCounts[idx],
                isToday = (idx == todayWeekdayIndex)
            )
        }

        val completedInWeek = dayCounts.sum()
        val totalCreatedOrDueInWeek = tasks.count {
            val due = it.dueTimestamp
            (due in startOfWeekMillis until endOfWeekMillis) || (it.createdAt in startOfWeekMillis until endOfWeekMillis)
        }.coerceAtLeast(completedInWeek)

        val completionRate = if (totalCreatedOrDueInWeek > 0) {
            ((completedInWeek.toFloat() / totalCreatedOrDueInWeek) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }

        var maxCompleted = -1
        var bestDayIdx = 0
        for (i in 0..6) {
            if (dayCounts[i] > maxCompleted) {
                maxCompleted = dayCounts[i]
                bestDayIdx = i
            }
        }
        val mostProductiveDay = if (maxCompleted > 0) {
            JalaliCalendar.WEEKDAY_NAMES[bestDayIdx]
        } else {
            "هنوز ثبت نشده"
        }

        val priorityMap = mutableMapOf<TaskPriority, Int>()
        for (p in TaskPriority.values()) {
            priorityMap[p] = tasks.count { it.priority == p }
        }

        val categoryMap = mutableMapOf<String, Int>()
        for (task in tasks) {
            categoryMap[task.category] = (categoryMap[task.category] ?: 0) + 1
        }

        val feedback = when {
            completionRate >= 80 -> "عملکرد فوق‌العاده! بیش از ۸۰٪ کارهای این هفته را با موفقیت تمام کرده‌اید."
            completionRate >= 50 -> "پیشرفت خوب و پیوسته. نیمی از اهداف هفتگی محقق شده است."
            completedInWeek > 0 -> "شروع به حرکت کرده‌اید! با کمی تمرکز بیشتر به اهداف هفته می‌رسید."
            else -> "هنوز در ابتدای مسیر این هفته هستید. اولین تسک را به پایان برسانید!"
        }

        return WeeklyStats(
            totalTasks = tasks.size,
            completedTasks = completedInWeek,
            pendingTasks = tasks.count { !it.isCompleted },
            completionRatePercent = completionRate,
            days = dayReports,
            mostProductiveDay = mostProductiveDay,
            priorityBreakdown = priorityMap,
            categoryBreakdown = categoryMap,
            feedbackMessage = feedback
        )
    }
}
