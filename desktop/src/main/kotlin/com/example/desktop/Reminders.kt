package com.example.desktop

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.desktop.data.DesktopRepository
import kotlinx.coroutines.delay
import java.time.LocalTime

/**
 * Task reminders while the desktop app is running: a Windows notification (via the tray icon)
 * when a task with a reminder reaches its time today. Each reminder fires once per session.
 */
object Reminders {
    /** Tasks due now: reminder on, not done, due today, time within the last [windowMinutes]. */
    fun due(tasks: List<TaskEntity>, today: JalaliDate, now: LocalTime, windowMinutes: Long = 2): List<TaskEntity> {
        val key = today.formatNumeric(false)
        return tasks.filter { t ->
            if (!t.hasAlarm || t.isCompleted || t.dueDateJalali != key) return@filter false
            val time = t.dueTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return@filter false
            !time.isAfter(now) && time.isAfter(now.minusMinutes(windowMinutes))
        }
    }

    suspend fun run(repository: DesktopRepository, notify: (String, String) -> Unit) {
        val fired = HashSet<String>()
        while (true) {
            val today = JalaliCalendar.now()
            for (t in due(repository.tasks.value, today, LocalTime.now())) {
                val key = "${t.syncId}|${t.dueDateJalali}|${t.dueTime}"
                if (fired.add(key)) notify("یادآور: ${t.title}", PersianText.toPersianDigits("ساعت ${t.dueTime} • ${t.category}"))
            }
            delay(30_000)
        }
    }
}
