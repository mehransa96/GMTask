package com.example.ai

import com.example.data.TaskEntity
import com.example.data.TaskPriority
import java.util.UUID

enum class ChatRole {
    USER, ASSISTANT
}

data class AssistantChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val suggestedTask: TaskEntity? = null,
    val isTaskSaved: Boolean = false
)

data class ExecutiveBriefing(
    val greeting: String,
    val dateSummary: String,
    val motivationalQuote: String,
    val focusAdvice: String,
    val productivityScoreText: String,
    val pendingCount: Int,
    val highPriorityCount: Int,
    val completedCount: Int,
    val overdueCount: Int
)

data class DailyPulse(
    val summaryText: String,
    val progressPercentage: Float,
    val completedCount: Int,
    val totalCount: Int,
    val upcomingDeadlines: List<UpcomingDeadlineItem>,
    val motivationalPill: String,
    val urgencyStatus: DailyPulseUrgency,
    val isAiGenerated: Boolean = false,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

data class UpcomingDeadlineItem(
    val taskId: Long,
    val title: String,
    val dueTime: String?,
    val dueDateJalali: String,
    val isToday: Boolean,
    val priority: TaskPriority,
    val remainingTimeText: String
)

enum class DailyPulseUrgency {
    ALL_DONE,
    ON_TRACK,
    BUSY,
    BEHIND,
    FREE
}

data class DayScheduleTimeBlock(
    val title: String,
    val timeSlot: String,
    val description: String,
    val tasks: List<TaskEntity>,
    val energyTip: String
)
