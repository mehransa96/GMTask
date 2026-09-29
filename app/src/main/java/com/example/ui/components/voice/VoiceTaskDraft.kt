package com.example.ui.components.voice

import com.example.ai.AiOutputSanitizer
import com.example.ai.AiTaskSuggestion
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.worker.ReminderTime

/**
 * The editable task shown after speech is analysed. Pure so the rules (no alarm without a
 * time, valid dates only, no blank titles) are unit tested.
 */
data class VoiceTaskDraft(
    val title: String,
    val dateJalali: String,
    /** `HH:mm`, or null for a task without a time. */
    val time: String?,
    val priority: TaskPriority,
    val category: String,
    val hasAlarm: Boolean
) {
    val canSave: Boolean get() = title.isNotBlank() && JalaliDate.parse(dateJalali) != null

    fun withTitle(value: String) = copy(title = value.take(AiOutputSanitizer.MAX_TITLE_LENGTH))

    fun withDate(date: JalaliDate) = copy(dateJalali = date.formatNumeric(persianDigits = false))

    /** Picking a time turns the reminder on; that is almost always why a time is set. */
    fun withTime(hour: Int, minute: Int) = copy(
        time = "%02d:%02d".format(java.util.Locale.ROOT, hour, minute),
        hasAlarm = true
    )

    fun withoutTime() = copy(time = null, hasAlarm = false)

    /** A reminder needs a time; toggling is a no-op without one. */
    fun toggleAlarm() = if (time == null) this else copy(hasAlarm = !hasAlarm)

    fun cyclePriority() = copy(
        priority = when (priority) {
            TaskPriority.LOW -> TaskPriority.MEDIUM
            TaskPriority.MEDIUM -> TaskPriority.HIGH
            TaskPriority.HIGH -> TaskPriority.URGENT
            TaskPriority.URGENT -> TaskPriority.LOW
        }
    )

    fun cycleCategory(): VoiceTaskDraft {
        val options = AiOutputSanitizer.KNOWN_CATEGORIES
        val next = (options.indexOf(category) + 1) % options.size
        return copy(category = options[next])
    }

    /** Null when the draft cannot be saved. */
    fun toTask(description: String, categoryColorHex: String?): TaskEntity? {
        if (!canSave) return null
        return TaskEntity(
            title = title.trim(),
            description = description,
            dueDateJalali = dateJalali,
            dueTime = time,
            priority = priority,
            category = category,
            categoryColor = categoryColorHex,
            hasAlarm = hasAlarm && time != null
        )
    }

    companion object {
        /** Sanitizes [suggestion]; invalid dates fall back to [defaultDate]. */
        fun from(suggestion: AiTaskSuggestion, defaultDate: JalaliDate): VoiceTaskDraft {
            val time = AiOutputSanitizer.time(suggestion.suggestedTime)
            return VoiceTaskDraft(
                title = AiOutputSanitizer.title(suggestion.title, ""),
                dateJalali = AiOutputSanitizer.date(suggestion.suggestedDateJalali, defaultDate.formatNumeric(persianDigits = false)),
                time = time,
                priority = suggestion.priority,
                category = AiOutputSanitizer.category(suggestion.category),
                hasAlarm = suggestion.hasAlarm && time != null
            )
        }

        /** Hour and minute to open a time picker at. */
        fun pickerStart(time: String?): Pair<Int, Int> =
            ReminderTime.parseTime(time)?.let { it.hour to it.minute } ?: (10 to 0)
    }
}
