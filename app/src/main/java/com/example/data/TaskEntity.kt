package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["dueDateJalali"]),
        Index(value = ["parentRecurringTaskId"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "کاری",
    val categoryColor: String? = null, // Color tagging hex code e.g. "#3B82F6"
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDateJalali: String, // Format: YYYY/MM/DD e.g. "1403/07/01"
    val dueTime: String? = null, // Format: HH:mm e.g. "14:30"
    val isCompleted: Boolean = false,
    val completedTimestamp: Long? = null,
    val hasAlarm: Boolean = false,
    val recurrence: TaskRecurrence = TaskRecurrence.NONE,
    val recurrenceInterval: Int = 1, // Repeat every N days/weeks/months (default 1)
    val recurrenceDaysOfWeek: String? = null, // Comma-separated days of week: "0,1,2,3,4,5,6" (0=Saturday ... 6=Friday)
    val recurrenceEndDateJalali: String? = null, // Optional end date: "1403/12/29"
    val recurrenceCount: Int? = null, // Optional total repeats limit
    val recurrenceCurrentIndex: Int = 1, // Current occurrence index
    val parentRecurringTaskId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** Globally unique, device independent identity used for cloud sync and backups. */
    @ColumnInfo(defaultValue = "")
    val syncId: String = newSyncId(),
    /** Last local modification time (epoch millis); drives last-write-wins conflict resolution. */
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    /** True while the row has local changes that have not been uploaded yet. */
    @ColumnInfo(defaultValue = "1")
    val isDirty: Boolean = true,
    /** Free-form labels, comma separated like note tags (e.g. "پروژه آلفا, فوری"). */
    @ColumnInfo(defaultValue = "")
    val tags: String = ""
) {
    companion object {
        fun newSyncId(): String = UUID.randomUUID().toString()
    }
}
