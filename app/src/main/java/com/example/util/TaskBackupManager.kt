package com.example.util

import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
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
 *  - v4: adds a `notes` array. Earlier backups silently left every note behind. Files without
 *        the array (v2/v3) import their tasks and leave the notes on the device untouched.
 *
 * Local ids in the file are only used to re-link recurring series; the repository assigns new
 * ids on import (see [com.example.data.TaskRepository.importTasks]).
 */
object TaskBackupManager {
    const val BACKUP_VERSION = 4

    /** Largest backup file read into memory; far above any real backup, far below an OOM. */
    const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

    /** A parsed backup. [hasNotesSection] is false for v2/v3 files, which never held notes. */
    data class ParsedBackup(val tasks: List<TaskEntity>, val notes: List<NoteEntity>, val hasNotesSection: Boolean)

    fun exportTasksToJson(
        tasks: List<TaskEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        notes: List<NoteEntity> = emptyList()
    ): String {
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
                    .put("tags", task.tags)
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
        root.put("noteCount", notes.size)
        root.put("notes", JSONArray().apply {
            notes.forEach { note ->
                put(
                    JSONObject()
                        .put("syncId", note.syncId)
                        .put("title", note.title)
                        .put("dateJalali", note.dateJalali)
                        .put("content", note.content)
                        .put("tags", note.tags)
                        .put("tagColorHex", note.tagColorHex)
                        .put("isPinned", note.isPinned)
                        .put("updatedAt", note.updatedAt)
                )
            }
        })
        return root.toString(2)
    }

    /**
     * Parses a backup. Accepts `{"tasks": [...]}` and a bare `[...]` array. Entries that are not
     * objects or have no title are skipped; unknown enum values fall back to defaults; dates are
     * normalised to `YYYY/MM/DD` with ASCII digits when they are valid Jalali dates.
     *
     * @throws IllegalArgumentException with a user-facing message if the file is not JSON.
     */
    fun parseTasksFromJson(jsonString: String): List<TaskEntity> = parseBackup(jsonString).tasks

    /**
     * Parses tasks and notes. Accepts `{"tasks": [...], "notes": [...]}` and a bare `[...]` task
     * array. Notes without content and title are skipped; invalid dates are normalised as for
     * tasks.
     *
     * @throws IllegalArgumentException with a user-facing message if the file is not JSON.
     */
    fun parseBackup(jsonString: String): ParsedBackup {
        val trimmed = jsonString.trim().removePrefix("\uFEFF")
        val (array, notesArray) = try {
            when {
                trimmed.startsWith("{") -> JSONObject(trimmed).let { (it.optJSONArray("tasks") ?: JSONArray()) to it.optJSONArray("notes") }
                trimmed.startsWith("[") -> JSONArray(trimmed) to null
                else -> throw IllegalArgumentException("فرمت فایل JSON نامعتبر است.")
            }
        } catch (e: JSONException) {
            throw IllegalArgumentException("فایل پشتیبان خراب است یا فرمت JSON معتبری ندارد.", e)
        }
        return ParsedBackup(parseTasks(array), notesArray?.let(::parseNotes).orEmpty(), notesArray != null)
    }

    private fun parseNotes(array: JSONArray): List<NoteEntity> {
        val notes = ArrayList<NoteEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim()
            val content = obj.optString("content", "")
            if (title.isBlank() && content.isBlank()) continue
            notes += NoteEntity(
                syncId = obj.nullableString("syncId") ?: java.util.UUID.randomUUID().toString(),
                title = title,
                dateJalali = normalizeDate(obj.optString("dateJalali", "")),
                content = content,
                tags = obj.optString("tags", ""),
                tagColorHex = obj.nullableString("tagColorHex") ?: "#3B82F6",
                isPinned = obj.optBoolean("isPinned", false),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }
        return notes
    }

    private fun parseTasks(array: JSONArray): List<TaskEntity> {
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
                tags = obj.optString("tags", ""),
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
