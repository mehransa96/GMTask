package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class AiProviderType(val displayNameFa: String, val defaultBaseUrl: String, val defaultModel: String) {
    GEMINI("Google Gemini (AI Studio)", "https://generativelanguage.googleapis.com", "gemini-3.5-flash"),
    OPENAI("OpenAI (ChatGPT)", "https://api.openai.com/v1", "gpt-4o-mini"),
    OPENROUTER("OpenRouter (چندمدلی)", "https://openrouter.ai/api/v1", "anthropic/claude-3.5-sonnet"),
    CLAUDE_COMPATIBLE("Anthropic Claude", "https://api.anthropic.com/v1", "claude-3-5-sonnet-20241022"),
    CUSTOM_OPENAI("سفارشی (OpenAI Compatible)", "https://api.openai.com/v1", "custom-model")
}

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val messageId: String = UUID.randomUUID().toString(),
    val role: String, // "user" or "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val providerName: String = "Gemini",
    val modelName: String = "gemini-3.5-flash",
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
