package com.example.util

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence

/** Task actions shared by the phone and Windows apps: duplicate and share as text. */
object TaskActions {

    const val COPY_SUFFIX = " (کپی)"

    /**
     * A new, open copy of [task] (new identity, same details). A copy of a recurring occurrence
     * starts its own series from the first occurrence instead of joining the original one.
     */
    fun duplicate(task: TaskEntity, now: Long = System.currentTimeMillis()): TaskEntity = task.copy(
        id = 0,
        title = if (task.title.endsWith(COPY_SUFFIX)) task.title else task.title + COPY_SUFFIX,
        isCompleted = false,
        completedTimestamp = null,
        recurrenceCurrentIndex = 1,
        parentRecurringTaskId = null,
        createdAt = now,
        updatedAt = now,
        isDirty = true,
        syncId = TaskEntity.newSyncId()
    )

    /** The task as readable text, e.g. to send in a messenger. */
    fun shareText(task: TaskEntity, today: JalaliDate): String = buildString {
        appendLine((if (task.isCompleted) "✅ " else "📌 ") + task.title)
        val due = JalaliDate.parse(task.dueDateJalali)
        val dateText = due?.let { date ->
            val relative = when (date.toEpochDay() - today.toEpochDay()) {
                0L -> " (امروز)"
                1L -> " (فردا)"
                -1L -> " (دیروز)"
                else -> ""
            }
            date.formatDetailed() + relative
        } ?: task.dueDateJalali
        appendLine("📅 " + dateText + (task.dueTime?.let { " — ساعت " + PersianText.toPersianDigits(it) } ?: ""))
        appendLine("⚡ اولویت: ${task.priority.titleFa}  •  🗂 ${task.category}")
        if (task.recurrence != TaskRecurrence.NONE) appendLine("🔁 تکرار: ${task.recurrence.titleFa}")
        val tags = Tags.parse(task.tags)
        if (tags.isNotEmpty()) appendLine(tags.joinToString(" ") { "#" + it.replace(' ', '_') })
        val description = task.description.trim()
        if (description.isNotEmpty()) {
            appendLine()
            val checklist = NoteChecklist.items(description).associateBy { it.lineIndex }
            description.lines().forEachIndexed { index, line ->
                val item = checklist[index]
                appendLine(if (item != null) (if (item.done) "☑ " else "☐ ") + item.text else line)
            }
        }
    }.trimEnd() // The user's title and description keep their own digits.
}
