package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TaskPriority(val label: String, val level: Int) {
    LOW("پایین", 1),
    MEDIUM("متوسط", 2),
    HIGH("بالا", 3),
    URGENT("فوری", 4)
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "کاری",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDateJalali: String = "", // e.g. "1405/06/30"
    val dueTime: String = "",       // e.g. "14:30"
    val dueTimestamp: Long = 0L,
    val isCompleted: Boolean = false,
    val completedAtTimestamp: Long? = null,
    val hasAlarm: Boolean = false,
    val isAlarmActive: Boolean = false,
    val isGoogleSynced: Boolean = false,
    val isCloudSynced: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
