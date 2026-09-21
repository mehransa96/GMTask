package com.example.data

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromPriority(priority: TaskPriority?): String {
        return priority?.name ?: TaskPriority.MEDIUM.name
    }

    @TypeConverter
    fun toPriority(value: String?): TaskPriority {
        return try {
            if (value != null) TaskPriority.valueOf(value) else TaskPriority.MEDIUM
        } catch (_: Exception) {
            TaskPriority.MEDIUM
        }
    }

    @TypeConverter
    fun fromRecurrence(recurrence: TaskRecurrence?): String {
        return recurrence?.name ?: TaskRecurrence.NONE.name
    }

    @TypeConverter
    fun toRecurrence(value: String?): TaskRecurrence {
        return try {
            if (value != null) TaskRecurrence.valueOf(value) else TaskRecurrence.NONE
        } catch (_: Exception) {
            TaskRecurrence.NONE
        }
    }
}
