package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity

/**
 * The assistant's opening message, built from the tasks as they are now. It is shown at the top
 * of an empty chat and never stored, so it cannot go stale (a stored greeting kept saying "no
 * plan today" with the date of the day the chat was first opened).
 */
object SecretaryGreeting {

    fun build(allTasks: List<TaskEntity>, today: JalaliDate): String {
        val todayStr = today.formatNumeric(false)
        val dueToday = allTasks.filter { it.dueDateJalali == todayStr }
        val open = dueToday.count { !it.isCompleted }
        val done = dueToday.size - open
        val overdue = allTasks.count { task ->
            !task.isCompleted && JalaliDate.parse(task.dueDateJalali)?.let { it < today } == true
        }
        return buildString {
            appendLine("سلام! من دستیار هوشمند **GMTask** هستم.")
            appendLine("امروز **${today.formatDetailed()}**")
            appendLine()
            if (dueToday.isEmpty() && overdue == 0) {
                appendLine("برای امروز وظیفه‌ای ثبت نشده است. بگویید چه برنامه‌ای دارید تا با هم بچینیم.")
            } else {
                if (dueToday.isNotEmpty()) appendLine("- امروز **$open** وظیفه باز و **$done** انجام‌شده دارید.")
                if (overdue > 0) appendLine("- **$overdue** وظیفه عقب‌افتاده منتظر تصمیم شماست.")
                appendLine()
                appendLine("هر سؤالی دارید بپرسید، یا با «وظیفه جدید» یک جمله را به وظیفه تبدیل کنید.")
            }
        }.trimEnd()
    }
}
