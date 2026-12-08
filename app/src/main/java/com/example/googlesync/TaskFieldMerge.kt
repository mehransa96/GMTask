package com.example.googlesync

import com.example.data.TaskEntity
import org.json.JSONObject

/**
 * The task fields that GMTask and Google Tasks share. Everything else (time, priority, tags,
 * recurrence, alarm, category colour) exists only in GMTask and is never touched by Google sync.
 *
 * [dueDateJalali] is null for a Google task without a date. GMTask needs a date on every task,
 * so such a task gets one locally ([localDue]); as long as the user does not change that date,
 * Google keeps seeing a task without a date.
 */
data class SyncedTaskFields(
    val title: String,
    val notes: String,
    val dueDateJalali: String?,
    val completed: Boolean,
    /** The date GMTask assigned to a Google task that has none (only in the base snapshot). */
    val localDue: String? = null
) {
    fun toJson(): String = JSONObject()
        .put("title", title)
        .put("notes", notes)
        .put("due", dueDateJalali ?: JSONObject.NULL)
        .put("completed", completed)
        .put("localDue", localDue ?: JSONObject.NULL)
        .toString()

    companion object {
        fun fromJson(json: String?): SyncedTaskFields? {
            if (json.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(json)
                SyncedTaskFields(
                    title = o.getString("title"),
                    notes = o.optString("notes"),
                    dueDateJalali = o.optStringOrNull("due"),
                    completed = o.optBoolean("completed"),
                    localDue = o.optStringOrNull("localDue")
                )
            }.getOrNull()
        }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

        /**
         * The shared fields of a local task. When the base says Google had no date and the task
         * still has the date GMTask assigned, the date counts as "none" so it is not pushed.
         */
        fun fromLocal(task: TaskEntity, base: SyncedTaskFields?): SyncedTaskFields {
            val due = if (base != null && base.dueDateJalali == null && task.dueDateJalali == base.localDue) null
            else task.dueDateJalali
            return SyncedTaskFields(task.title, task.description, due, task.isCompleted)
        }

        fun fromRemote(task: GoogleTask): SyncedTaskFields = SyncedTaskFields(
            title = task.title,
            notes = task.notes,
            dueDateJalali = GoogleDates.isoDateToJalali(task.dueDate),
            completed = task.completed
        )
    }
}

/** What one merge decided, field by field. */
data class TaskMergeResult(
    val merged: SyncedTaskFields,
    /** The local row must be updated to [merged]. */
    val updateLocal: Boolean,
    /** Google must be updated to [merged]. */
    val updateRemote: Boolean,
    /** Fields both sides changed differently; decided by the newer edit. */
    val conflicts: Set<String>
)

/**
 * Field-level three-way merge between a local task, its Google copy and the snapshot taken at
 * the last successful sync ([base]). For each field:
 *  - both sides equal → keep it;
 *  - only one side changed since [base] → take that side;
 *  - both changed differently (or there is no base yet) → the newer edit wins and the field is
 *    reported in [TaskMergeResult.conflicts].
 * So editing the title on the phone and ticking the task done in Google both survive.
 */
object TaskFieldMerge {
    const val TITLE = "title"
    const val NOTES = "notes"
    const val DUE = "due"
    const val COMPLETED = "completed"

    fun merge(
        base: SyncedTaskFields?,
        local: SyncedTaskFields,
        remote: SyncedTaskFields,
        localUpdatedAt: Long,
        remoteUpdatedAt: Long
    ): TaskMergeResult {
        val conflicts = mutableSetOf<String>()
        val localNewer = localUpdatedAt >= remoteUpdatedAt

        fun <T> pick(name: String, b: T?, l: T, r: T, hasBase: Boolean): T = when {
            l == r -> l
            hasBase && l == b -> r
            hasBase && r == b -> l
            else -> {
                conflicts += name
                if (localNewer) l else r
            }
        }

        val hasBase = base != null
        val merged = SyncedTaskFields(
            title = pick(TITLE, base?.title, local.title, remote.title, hasBase),
            notes = pick(NOTES, base?.notes, local.notes, remote.notes, hasBase),
            dueDateJalali = pick(DUE, base?.dueDateJalali, local.dueDateJalali, remote.dueDateJalali, hasBase),
            completed = pick(COMPLETED, base?.completed, local.completed, remote.completed, hasBase)
        )
        return TaskMergeResult(
            merged = merged,
            updateLocal = !sameShared(merged, local),
            updateRemote = !sameShared(merged, remote),
            conflicts = conflicts
        )
    }

    private fun sameShared(a: SyncedTaskFields, b: SyncedTaskFields) =
        a.title == b.title && a.notes == b.notes && a.dueDateJalali == b.dueDateJalali && a.completed == b.completed
}
