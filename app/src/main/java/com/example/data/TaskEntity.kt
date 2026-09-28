package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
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
    val createdAt: Long = System.currentTimeMillis()
)
