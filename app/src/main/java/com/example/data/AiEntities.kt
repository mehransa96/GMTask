package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val messageId: String = UUID.randomUUID().toString(),
    val role: String, // "user" or "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val providerName: String = "Gemini",
    val modelName: String = com.example.ai.AiModels.GEMINI_TEXT,
    val suggestedTaskJson: String? = null,
    val isTaskSaved: Boolean = false
)

@Entity(tableName = "ai_user_memories")
data class AiUserMemoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val memoryKey: String, // e.g. "PROFILE", "WORK_STYLE", "GOALS", "PREFERENCES"
    val titleFa: String,
    val content: String,
    val category: String = "عمومی",
    val updatedAt: Long = System.currentTimeMillis()
)
