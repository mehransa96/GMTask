package com.example.util

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * JSON export/import of tasks.
 *
 * Format history:
 *  - v2: task fields, local ids.
 *  - v3: adds `syncId` and `updatedAt`, so re-importing a backup updates existing tasks instead
 *        of duplicating them. v2 files remain importable.
 *
 * Local ids in the file are only used to re-link recurring series; the repository assigns new
 * ids on import (see [com.example.data.TaskRepository.importTasks]).
 */
object TaskBackupManager {
    const val BACKUP_VERSION = 3

    fun exportTasksToJson(tasks: List<TaskEntity>, nowMillis: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)
        root.put("appName", "GMTask")
        root.put("exportTimestamp", nowMillis)
        root.put("taskCount", tasks.size)

        val array = JSONArray()
        for (task in tasks) {
            array.put(
                JSONObject()
                    .put("id", task.id)
                    .put("syncId", task.syncId)
                    .put("title", task.title)
                    .put("description", task.description)
                    .put("category", task.category)
                    .put("categoryColor", task.categoryColor ?: JSONObject.NULL)
                    .put("priority", task.priority.name)
                    .put("dueDateJalali", task.dueDateJalali)
                    .put("dueTime", task.dueTime ?: JSONObject.NULL)
                    .put("isCompleted", task.isCompleted)
                    .put("completedTimestamp", task.completedTimestamp ?: JSONObject.NULL)
                    .put("hasAlarm", task.hasAlarm)
                    .put("recurrence", task.recurrence.name)
                    .put("recurrenceInterval", task.recurrenceInterval)
                    .put("recurrenceDaysOfWeek", task.recurrenceDaysOfWeek ?: JSONObject.NULL)
                    .put("recurrenceEndDateJalali", task.recurrenceEndDateJalali ?: JSONObject.NULL)
                    .put("recurrenceCount", task.recurrenceCount ?: JSONObject.NULL)
                    .put("recurrenceCurrentIndex", task.recurrenceCurrentIndex)
                    .put("parentRecurringTaskId", task.parentRecurringTaskId ?: JSONObject.NULL)
                    .put("createdAt", task.createdAt)
                    .put("updatedAt", task.updatedAt)
            )
        }
        root.put("tasks", array)
        return root.toString(2)
    }

    /**
     * Parses a backup. Accepts `{"tasks": [...]}` and a bare `[...]` array. Entries that are not
     * objects or have no title are skipped; unknown enum values fall back to defaults; dates are
     * normalised to `YYYY/MM/DD` with ASCII digits when they are valid Jalali dates.
     *
     * @throws IllegalArgumentException with a user-facing message if the file is not JSON.
     */
    fun parseTasksFromJson(jsonString: String): List<TaskEntity> {
        val trimmed = jsonString.trim().removePrefix("﻿")
        val array = try {
            when {
                trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("tasks") ?: JSONArray()
                trimmed.startsWith("[") -> JSONArray(trimmed)
                else -> throw IllegalArgumentException("فرمت فایل JSON نامعتبر است.")
            }
        } catch (e: JSONException) {
            throw IllegalArgumentException("فایل پشتیبان خراب است یا فرمت JSON معتبری ندارد.", e)
        }

        val tasks = ArrayList<TaskEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim()
            if (title.isBlank()) continue

            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            tasks += TaskEntity(
                id = obj.optLong("id", 0L),
                syncId = obj.nullableString("syncId") ?: TaskEntity.newSyncId(),
                title = title,
                description = obj.optString("description", ""),
                category = obj.optString("category", "عمومی").ifBlank { "عمومی" },
                categoryColor = obj.nullableString("categoryColor"),
                priority = enumOr(obj.optString("priority"), TaskPriority.MEDIUM),
                dueDateJalali = normalizeDate(obj.optString("dueDateJalali", "")),
                dueTime = obj.nullableString("dueTime"),
                isCompleted = obj.optBoolean("isCompleted", false),
                completedTimestamp = if (obj.isNull("completedTimestamp")) null else obj.optLong("completedTimestamp"),
                hasAlarm = obj.optBoolean("hasAlarm", false),
                recurrence = enumOr(obj.optString("recurrence"), TaskRecurrence.NONE),
                recurrenceInterval = obj.optInt("recurrenceInterval", 1).coerceAtLeast(1),
                recurrenceDaysOfWeek = obj.nullableString("recurrenceDaysOfWeek"),
                recurrenceEndDateJalali = obj.nullableString("recurrenceEndDateJalali")?.let(::normalizeDate),
                recurrenceCount = if (obj.isNull("recurrenceCount")) null else obj.optInt("recurrenceCount"),
                recurrenceCurrentIndex = obj.optInt("recurrenceCurrentIndex", 1),
                parentRecurringTaskId = if (obj.isNull("parentRecurringTaskId")) null else obj.optLong("parentRecurringTaskId"),
                createdAt = createdAt,
                updatedAt = obj.optLong("updatedAt", createdAt)
            )
        }
        return tasks
    }

    private fun normalizeDate(raw: String): String =
        JalaliDate.parse(raw)?.formatNumeric(persianDigits = false) ?: raw

    private fun JSONObject.nullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
