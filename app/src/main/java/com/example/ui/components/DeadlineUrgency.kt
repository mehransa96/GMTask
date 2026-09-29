package com.example.ui.components

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.util.TaskTimeInput

/** How close a timed task is to its deadline; pure so it can be tested without a clock. */
sealed interface DeadlineUrgency {
    data object Normal : DeadlineUrgency
    data class Imminent(val minutesRemaining: Int) : DeadlineUrgency
    data object Overdue : DeadlineUrgency

    companion object {
        const val IMMINENT_WINDOW_MINUTES = 120

        fun of(
            dueDateJalali: String,
            dueTime: String?,
            isCompleted: Boolean,
            today: JalaliDate,
            nowMinuteOfDay: Int
        ): DeadlineUrgency {
            if (isCompleted) return Normal
            val time = (TaskTimeInput.parse(dueTime) as? TaskTimeInput.Result.Valid)?.hhmm ?: return Normal
            val date = JalaliDate.parse(dueDateJalali) ?: return Normal
            return when {
                date < today -> Overdue
                date > today -> Normal
                else -> {
                    val (h, m) = time.split(":").map(String::toInt)
                    val diff = h * 60 + m - nowMinuteOfDay
                    when {
                        diff < 0 -> Overdue
                        diff <= IMMINENT_WINDOW_MINUTES -> Imminent(diff)
                        else -> Normal
                    }
                }
            }
        }

        /** Chip text, e.g. "۱۴:۳۰ (۲۵ دقیقه مانده)", with Persian digits. */
        fun label(dueTime: String, urgency: DeadlineUrgency): String = PersianText.toPersianDigits(
            when (urgency) {
                Normal -> dueTime
                Overdue -> "$dueTime (گذشته از موعد)"
                is Imminent -> when {
                    urgency.minutesRemaining == 0 -> "$dueTime (همین حالا)"
                    urgency.minutesRemaining <= 60 -> "$dueTime (${urgency.minutesRemaining} دقیقه مانده)"
                    else -> {
                        val h = urgency.minutesRemaining / 60
                        val m = urgency.minutesRemaining % 60
                        if (m == 0) "$dueTime ($h ساعت مانده)" else "$dueTime ($h ساعت و $m دقیقه مانده)"
                    }
                }
            }
        )
    }
}
