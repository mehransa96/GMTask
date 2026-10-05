package com.example.ai

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskPriority

/**
 * Reads the scheduling hints in a task title as it is typed ("جلسه با تیم فردا ساعت ۱۰ فوری")
 * with [LocalTaskParser], so the add form can offer to fill date, time, priority and category
 * in one tap. On-device only: nothing leaves the phone.
 */
object QuickAddDetector {

    data class Detection(
        /** The title without the words that were turned into fields. */
        val title: String,
        val date: JalaliDate?,
        /** `HH:mm`. */
        val time: String?,
        val priority: TaskPriority?,
        val category: String?
    ) {
        /** "فردا · ۱۰:۰۰ · فوری · کاری" for the suggestion chip. */
        fun summaryFa(today: JalaliDate): String = listOfNotNull(
            date?.let { relativeFa(it, today) },
            time,
            priority?.titleFa,
            category
        ).joinToString(" · ").let(PersianText::toPersianDigits)
    }

    /**
     * What [text] adds on top of the form's current [currentDate]; null when it names nothing
     * new (or when only scheduling words were typed, which would leave no title).
     */
    fun detect(text: String, today: JalaliDate, currentDate: JalaliDate): Detection? {
        if (text.isBlank()) return null
        val parsed = LocalTaskParser.parse(text, today, defaultDate = currentDate)
        val date = JalaliDate.parse(parsed.suggestedDateJalali)?.takeIf { it != currentDate }
        val time = parsed.suggestedTime.ifBlank { null }
        val priority = parsed.priority.takeIf { it != TaskPriority.MEDIUM }
        // The parser only names the app's built-in categories; its fallback "عمومی" is not a finding.
        val category = parsed.category.takeIf { it != "عمومی" }
        if (date == null && time == null && priority == null) return null
        val title = parsed.title.trim()
        if (title.isEmpty() || PersianText.normalizeForSearch(title) == PersianText.normalizeForSearch(text.trim())) {
            // Nothing was removed from the title, so the hint would not match what the user sees.
            return null
        }
        return Detection(title, date, time, priority, category)
    }

    private fun relativeFa(date: JalaliDate, today: JalaliDate): String = when (date.toEpochDay() - today.toEpochDay()) {
        0L -> "امروز"
        1L -> "فردا"
        2L -> "پس‌فردا"
        else -> "${date.day} ${date.getMonthName()}"
    }
}
