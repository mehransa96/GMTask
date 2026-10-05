package com.example.ui.components

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.util.TaskTimeInput

/** What the task editor collected; kept free of Compose so it can be unit tested. */
data class TaskFormFields(
    val title: String,
    val description: String = "",
    val category: String,
    val categoryColor: String? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDateJalali: String,
    val dueTimeInput: String = "",
    val hasAlarm: Boolean = false,
    val recurrence: TaskRecurrence = TaskRecurrence.NONE,
    val recurrenceInterval: Int = 1,
    val daysOfWeek: Set<Int> = emptySet(),
    val hasEndDate: Boolean = false,
    val recurrenceEndDateJalali: String? = null,
    val tags: String = ""
)

enum class TaskFormError(val messageFa: String) {
    BLANK_TITLE("عنوان وظیفه نمی‌تواند خالی باشد."),
    INVALID_TIME(com.example.calendar.PersianText.toPersianDigits("ساعت را به شکل 14:30 وارد کنید (00:00 تا 23:59).")),
    END_BEFORE_DUE("تاریخ پایان تکرار نمی‌تواند پیش از تاریخ وظیفه باشد.")
}

object TaskForm {
    fun validate(fields: TaskFormFields): TaskFormError? {
        if (fields.title.isBlank()) return TaskFormError.BLANK_TITLE
        if (TaskTimeInput.parse(fields.dueTimeInput) == TaskTimeInput.Result.Invalid) return TaskFormError.INVALID_TIME
        if (fields.recurrence != TaskRecurrence.NONE && fields.hasEndDate) {
            val due = JalaliDate.parse(fields.dueDateJalali)
            val end = JalaliDate.parse(fields.recurrenceEndDateJalali)
            if (due != null && end != null && end < due) return TaskFormError.END_BEFORE_DUE
        }
        return null
    }

    /**
     * Builds the task to save. Editing starts from [original] so its identity survives: the
     * editor used to construct a brand-new entity, which gave every edited task a new sync id
     * and creation time. The cloud copy under the old sync id was never deleted and came back
     * as a duplicate on the next sync, and the old reminder was never cancelled.
     *
     * Call only when [validate] returned null.
     */
    fun build(original: TaskEntity?, fields: TaskFormFields): TaskEntity {
        val recurring = fields.recurrence != TaskRecurrence.NONE
        val dueTime = (TaskTimeInput.parse(fields.dueTimeInput) as? TaskTimeInput.Result.Valid)?.hhmm
        val base = original ?: TaskEntity(title = fields.title.trim(), dueDateJalali = fields.dueDateJalali)
        return base.copy(
            title = fields.title.trim(),
            description = fields.description.trim(),
            category = fields.category,
            categoryColor = fields.categoryColor,
            priority = fields.priority,
            dueDateJalali = fields.dueDateJalali,
            dueTime = dueTime,
            hasAlarm = fields.hasAlarm,
            recurrence = fields.recurrence,
            recurrenceInterval = if (recurring) fields.recurrenceInterval.coerceAtLeast(1) else 1,
            recurrenceDaysOfWeek = if (fields.recurrence == TaskRecurrence.WEEKLY && fields.daysOfWeek.isNotEmpty()) {
                fields.daysOfWeek.sorted().joinToString(",")
            } else null,
            recurrenceEndDateJalali = if (recurring && fields.hasEndDate) fields.recurrenceEndDateJalali else null,
            tags = com.example.util.Tags.format(com.example.util.Tags.parse(fields.tags))
        )
    }
}
