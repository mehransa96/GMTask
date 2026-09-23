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
    val parentRecurringTaskId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
