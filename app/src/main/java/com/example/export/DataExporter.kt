package com.example.export

import android.content.Context
import android.content.Intent
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import org.json.JSONArray
import org.json.JSONObject

object DataExporter {

    fun exportToJson(tasks: List<TaskEntity>): String {
        val array = JSONArray()
        for (task in tasks) {
            val obj = JSONObject().apply {
                put("id", task.id)
                put("title", task.title)
                put("description", task.description)
                put("category", task.category)
                put("priority", task.priority.name)
                put("priorityLabel", task.priority.label)
                put("dueDateJalali", task.dueDateJalali)
                put("dueTime", task.dueTime)
                put("dueTimestamp", task.dueTimestamp)
                put("isCompleted", task.isCompleted)
                put("completedAtTimestamp", task.completedAtTimestamp ?: 0L)
                put("hasAlarm", task.hasAlarm)
                put("createdAt", task.createdAt)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun parseTasksFromJson(jsonString: String): List<TaskEntity> {
        val list = mutableListOf<TaskEntity>()
        val array = JSONArray(jsonString)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val priorityStr = obj.optString("priority", "MEDIUM")
            val priority = try {
                com.example.data.TaskPriority.valueOf(priorityStr)
            } catch (e: Exception) {
                com.example.data.TaskPriority.MEDIUM
            }
            list.add(
                TaskEntity(
                    id = 0, // Fresh auto-id for imported tasks
                    title = obj.optString("title", ""),
                    description = obj.optString("description", ""),
                    category = obj.optString("category", "عمومی"),
                    priority = priority,
                    dueDateJalali = obj.optString("dueDateJalali", ""),
                    dueTime = obj.optString("dueTime", ""),
                    dueTimestamp = obj.optLong("dueTimestamp", 0L),
                    isCompleted = obj.optBoolean("isCompleted", false),
                    completedAtTimestamp = if (obj.has("completedAtTimestamp")) obj.optLong("completedAtTimestamp") else null,
                    hasAlarm = obj.optBoolean("hasAlarm", false),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
        return list
    }

    fun exportToCsv(tasks: List<TaskEntity>): String {
        val sb = StringBuilder()
        // UTF-8 BOM for Persian characters in Excel
        sb.append('\uFEFF')
        sb.appendLine("شناسه,عنوان,توضیحات,دسته‌بندی,اولویت,تاریخ شمسی,ساعت,وضعیت")

        for (task in tasks) {
            val status = if (task.isCompleted) "انجام شده" else "در انتظار"
            val cleanTitle = "\"${task.title.replace("\"", "\"\"")}\""
            val cleanDesc = "\"${task.description.replace("\"", "\"\"")}\""
            sb.appendLine("${task.id},$cleanTitle,$cleanDesc,${task.category},${task.priority.label},${task.dueDateJalali},${task.dueTime},$status")
        }
        return sb.toString()
    }

    fun exportToTextSummary(tasks: List<TaskEntity>): String {
        val today = JalaliCalendar.now()
        val sb = StringBuilder()
        sb.appendLine("📋 گزارش وظایف تسک‌یار")
        sb.appendLine("تاریخ: ${today.formatHuman()}")
        sb.appendLine("تعداد کل: ${JalaliCalendar.toPersianDigits(tasks.size.toString())}")
        val completedCount = tasks.count { it.isCompleted }
        sb.appendLine("انجام شده: ${JalaliCalendar.toPersianDigits(completedCount.toString())}")
        sb.appendLine("باقی‌مانده: ${JalaliCalendar.toPersianDigits((tasks.size - completedCount).toString())}")
        sb.appendLine("----------------------------------")

        val pending = tasks.filter { !it.isCompleted }
        if (pending.isNotEmpty()) {
            sb.appendLine("📌 کارهای در دست اقدام:")
            for ((index, task) in pending.withIndex()) {
                val num = JalaliCalendar.toPersianDigits((index + 1).toString())
                val dateInfo = if (task.dueDateJalali.isNotBlank()) " [${task.dueDateJalali} ${task.dueTime}]" else ""
                sb.appendLine("$num. ${task.title}$dateInfo (${task.priority.label} - ${task.category})")
            }
        } else {
            sb.appendLine("✨ تبریک! هیچ کار باقی‌مانده‌ای ندارید.")
        }

        val completed = tasks.filter { it.isCompleted }
        if (completed.isNotEmpty()) {
            sb.appendLine("\n✅ کارهای انجام شده:")
            for ((index, task) in completed.withIndex()) {
                val num = JalaliCalendar.toPersianDigits((index + 1).toString())
                sb.appendLine("$num. ${task.title}")
            }
        }

        return sb.toString()
    }

    fun shareText(context: Context, text: String, title: String) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_TITLE, title)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, title)
        context.startActivity(shareIntent)
    }
}
