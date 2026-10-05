package com.example.util

import com.example.calendar.HolidayInfo
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.data.TaskEntity

/**
 * The calendar's agenda: the coming days that have something on them (tasks or an official
 * holiday), and a month's totals for the header. Shared by the phone and Windows apps.
 */
object Agenda {

    data class Day(val date: JalaliDate, val tasks: List<TaskEntity>, val holiday: HolidayInfo?)

    data class MonthSummary(val total: Int, val done: Int, val busiestDay: JalaliDate?) {
        val open: Int get() = total - done
    }

    /**
     * Days from [from] for [days] days. Today is always listed (so the agenda never starts in the
     * middle of next week); other days only when they hold a task or a holiday. Tasks of a day are
     * ordered: open before done, timed by time, then untimed by priority.
     */
    fun build(tasks: List<TaskEntity>, from: JalaliDate, days: Int, today: JalaliDate = from): List<Day> {
        val byDate = tasks.groupBy { it.dueDateJalali }
        return (0 until days).mapNotNull { offset ->
            val date = from.plusDays(offset)
            val onDay = byDate[date.formatNumeric(false)].orEmpty().sortedWith(DAY_ORDER)
            val holiday = PersianHolidays.getHoliday(date.year, date.month, date.day)
            if (onDay.isEmpty() && holiday == null && date != today) null else Day(date, onDay, holiday)
        }
    }

    fun monthSummary(tasks: List<TaskEntity>, year: Int, month: Int): MonthSummary {
        val prefix = JalaliDate(year, month, 1).formatNumeric(false).substring(0, 8) // "1405/07/"
        val inMonth = tasks.filter { it.dueDateJalali.startsWith(prefix) }
        val busiest = inMonth.groupBy { it.dueDateJalali }
            .maxWithOrNull(compareBy<Map.Entry<String, List<TaskEntity>>> { it.value.size }.thenByDescending { it.key })
            ?.takeIf { it.value.size > 1 }
            ?.key?.let(JalaliDate::parse)
        return MonthSummary(total = inMonth.size, done = inMonth.count { it.isCompleted }, busiestDay = busiest)
    }

    data class Holiday(val date: JalaliDate, val title: String)

    /** Official holidays of a Jalali year, in date order (for the calendar's year list). */
    fun yearHolidays(year: Int): List<Holiday> = (1..12).flatMap { month ->
        PersianHolidays.getMonthHolidays(year, month)
            .filter { it.isOfficial }
            .map { Holiday(JalaliDate(year, month, it.day), it.title) }
    }

    private val DAY_ORDER: Comparator<TaskEntity> =
        compareBy<TaskEntity> { it.isCompleted }
            .thenBy { it.dueTime == null }
            .thenBy { it.dueTime.orEmpty() }
            .thenByDescending { it.priority.level }
            .thenBy { it.id }

    /** "امروز", "فردا" or the weekday name, for agenda headers. */
    fun dayLabelFa(date: JalaliDate, today: JalaliDate): String = when (date.toEpochDay() - today.toEpochDay()) {
        0L -> "امروز"
        1L -> "فردا"
        else -> JalaliCalendar.weekdayName(date.dayOfWeek())
    }
}
