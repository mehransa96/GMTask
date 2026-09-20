package com.example.sync

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object GoogleCalendarSync {

    fun createInsertCalendarIntent(task: TaskEntity): Intent {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, task.title)
            putExtra(CalendarContract.Events.DESCRIPTION, buildString {
                if (task.description.isNotBlank()) appendLine(task.description)
                appendLine("دسته‌بندی: ${task.category}")
                appendLine("اولویت: ${task.priority.label}")
                appendLine("ثبت شده در اپلیکیشن تسک‌یار")
            })

            val startTime = if (task.dueTimestamp > 0) {
                task.dueTimestamp
            } else {
                System.currentTimeMillis() + 3600_000L
            }
            val endTime = startTime + 3600_000L // 1 hour duration

            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startTime)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endTime)
            putExtra(CalendarContract.Events.ALL_DAY, task.dueTime.isBlank())
            putExtra(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }
        return intent
    }

    fun generateICalendarString(tasks: List<TaskEntity>): String {
        val dateFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//TaskYar//Persian Task Manager//FA")
        sb.appendLine("CALSCALE:GREGORIAN")
        sb.appendLine("METHOD:PUBLISH")

        val nowStr = dateFormat.format(Date())

        for (task in tasks) {
            val startMillis = if (task.dueTimestamp > 0) task.dueTimestamp else task.createdAt
            val endMillis = startMillis + 3600_000L

            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:taskyar-${task.id}@taskyar.app")
            sb.appendLine("DTSTAMP:$nowStr")
            sb.appendLine("DTSTART:${dateFormat.format(Date(startMillis))}")
            sb.appendLine("DTEND:${dateFormat.format(Date(endMillis))}")
            sb.appendLine("SUMMARY:${task.title}")
            sb.appendLine("DESCRIPTION:${task.description.replace("\n", "\\n")} [اولویت: ${task.priority.label}]")
            sb.appendLine("STATUS:${if (task.isCompleted) "COMPLETED" else "CONFIRMED"}")
            sb.appendLine("CATEGORIES:${task.category}")
            sb.appendLine("END:VEVENT")
        }

        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }
}
