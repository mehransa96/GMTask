package com.example.util

import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import org.json.JSONArray
import org.json.JSONObject

object TaskBackupManager {
    private const val BACKUP_VERSION = 2

    /**
     * Serializes a list of TaskEntity into a formatted JSON string.
     */
    fun exportTasksToJson(tasks: List<TaskEntity>): String {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)
        root.put("appName", "GMTask")
        root.put("exportTimestamp", System.currentTimeMillis())
        root.put("taskCount", tasks.size)

        val array = JSONArray()
        for (task in tasks) {
            val obj = JSONObject()
            obj.put("id", task.id)
            obj.put("title", task.title)
            obj.put("description", task.description)
            obj.put("category", task.category)
            if (task.categoryColor != null) {
                obj.put("categoryColor", task.categoryColor)
            } else {
                obj.put("categoryColor", JSONObject.NULL)
            }
            obj.put("priority", task.priority.name)
            obj.put("dueDateJalali", task.dueDateJalali)
            if (task.dueTime != null) {
                obj.put("dueTime", task.dueTime)
            } else {
                obj.put("dueTime", JSONObject.NULL)
            }
            obj.put("isCompleted", task.isCompleted)
            if (task.completedTimestamp != null) {
                obj.put("completedTimestamp", task.completedTimestamp)
            } else {
                obj.put("completedTimestamp", JSONObject.NULL)
            }
            obj.put("hasAlarm", task.hasAlarm)
            obj.put("recurrence", task.recurrence.name)
            obj.put("recurrenceInterval", task.recurrenceInterval)
            if (task.recurrenceDaysOfWeek != null) {
                obj.put("recurrenceDaysOfWeek", task.recurrenceDaysOfWeek)
            } else {
                obj.put("recurrenceDaysOfWeek", JSONObject.NULL)
            }
            if (task.recurrenceEndDateJalali != null) {
                obj.put("recurrenceEndDateJalali", task.recurrenceEndDateJalali)
            } else {
                obj.put("recurrenceEndDateJalali", JSONObject.NULL)
            }
            if (task.recurrenceCount != null) {
                obj.put("recurrenceCount", task.recurrenceCount)
            } else {
                obj.put("recurrenceCount", JSONObject.NULL)
            }
            obj.put("recurrenceCurrentIndex", task.recurrenceCurrentIndex)
            if (task.parentRecurringTaskId != null) {
                obj.put("parentRecurringTaskId", task.parentRecurringTaskId)
            } else {
                obj.put("parentRecurringTaskId", JSONObject.NULL)
            }
            obj.put("createdAt", task.createdAt)
            array.put(obj)
        }
        root.put("tasks", array)

        return root.toString(2)
    }

    /**
     * Parses a JSON string into a list of TaskEntity objects.
     * Supports both {"tasks": [...]} structure and raw array [...] format.
     */
    fun parseTasksFromJson(jsonString: String, resetIdsForImport: Boolean = true): List<TaskEntity> {
        val tasks = mutableListOf<TaskEntity>()
        val trimmed = jsonString.trim()
        val array = if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            root.optJSONArray("tasks") ?: JSONArray()
        } else if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            throw IllegalArgumentException("فرمت فایل JSON نامعتبر است.")
        }

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val title = obj.optString("title", "").trim()
            if (title.isBlank()) continue

            val description = obj.optString("description", "")
            val category = obj.optString("category", "عمومی")
            val categoryColor = if (obj.has("categoryColor") && !obj.isNull("categoryColor")) {
                obj.optString("categoryColor")
            } else null
            val priorityStr = obj.optString("priority", TaskPriority.MEDIUM.name)
            val priority = try {
                TaskPriority.valueOf(priorityStr)
            } catch (_: Exception) {
                TaskPriority.MEDIUM
            }

            val dueDateJalali = obj.optString("dueDateJalali", "")
            val dueTime = if (obj.has("dueTime") && !obj.isNull("dueTime")) {
                obj.optString("dueTime")
            } else null

            val isCompleted = obj.optBoolean("isCompleted", false)
            val completedTimestamp = if (obj.has("completedTimestamp") && !obj.isNull("completedTimestamp")) {
                obj.optLong("completedTimestamp")
            } else null

            val hasAlarm = obj.optBoolean("hasAlarm", false)
            val recurrenceStr = obj.optString("recurrence", TaskRecurrence.NONE.name)
            val recurrence = try {
                TaskRecurrence.valueOf(recurrenceStr)
            } catch (_: Exception) {
                TaskRecurrence.NONE
            }

            val recurrenceInterval = obj.optInt("recurrenceInterval", 1)
            val recurrenceDaysOfWeek = if (obj.has("recurrenceDaysOfWeek") && !obj.isNull("recurrenceDaysOfWeek")) {
                obj.optString("recurrenceDaysOfWeek")
            } else null
            val recurrenceEndDateJalali = if (obj.has("recurrenceEndDateJalali") && !obj.isNull("recurrenceEndDateJalali")) {
                obj.optString("recurrenceEndDateJalali")
            } else null
            val recurrenceCount = if (obj.has("recurrenceCount") && !obj.isNull("recurrenceCount")) {
                obj.optInt("recurrenceCount")
            } else null
            val recurrenceCurrentIndex = obj.optInt("recurrenceCurrentIndex", 1)

            val parentRecurringTaskId = if (obj.has("parentRecurringTaskId") && !obj.isNull("parentRecurringTaskId")) {
                obj.optLong("parentRecurringTaskId")
            } else null

            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())

            tasks.add(
                TaskEntity(
                    id = if (resetIdsForImport) 0L else obj.optLong("id", 0L),
                    title = title,
                    description = description,
                    category = category,
                    categoryColor = categoryColor,
                    priority = priority,
                    dueDateJalali = dueDateJalali,
                    dueTime = dueTime,
                    isCompleted = isCompleted,
                    completedTimestamp = completedTimestamp,
                    hasAlarm = hasAlarm,
                    recurrence = recurrence,
                    recurrenceInterval = recurrenceInterval,
                    recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                    recurrenceEndDateJalali = recurrenceEndDateJalali,
                    recurrenceCount = recurrenceCount,
                    recurrenceCurrentIndex = recurrenceCurrentIndex,
                    parentRecurringTaskId = parentRecurringTaskId,
                    createdAt = createdAt
                )
            )
        }

        return tasks
    }
}
