package com.example.ai

import com.example.data.AiProviderType

/**
 * The single place for AI model identifiers.
 *
 * Verified against the providers' official model pages on 2026-09-29:
 *  - ai.google.dev/gemini-api/docs/models
 *  - platform.claude.com/docs/en/models/overview
 *  - developers.openai.com/api/docs/models
 *  - openrouter.ai/anthropic
 * Model ids change often; when updating, re-check those pages and extend [RETIRED] so settings
 * saved with an old default keep working.
 */
object AiModels {
    const val GEMINI_TEXT = "gemini-3.8-flash"
    const val GEMINI_IMAGE = "gemini-3.1-flash-image"
    const val GEMINI_TRANSCRIBE = "gemini-3.5-transcribe"
    const val OPENAI_TEXT = "gpt-6-luna"
    const val OPENROUTER_TEXT = "anthropic/claude-sonnet-5.5"
    const val CLAUDE_TEXT = "claude-sonnet-5-5"

    /** Quick picks shown in settings; any other id can still be typed. */
    fun suggestions(provider: AiProviderType): List<String> = when (provider) {
        AiProviderType.GEMINI -> listOf(GEMINI_TEXT, "gemini-3.5-flash-lite", "gemini-3.1-pro-preview")
        AiProviderType.OPENAI -> listOf(OPENAI_TEXT, "gpt-6.1-sol", "gpt-6-astra")
        AiProviderType.OPENROUTER -> listOf(OPENROUTER_TEXT, "anthropic/claude-haiku-4.5", "google/gemini-3.8-flash")
        AiProviderType.CLAUDE_COMPATIBLE -> listOf(CLAUDE_TEXT, "claude-haiku-4-5-20251001", "claude-opus-5-5")
        AiProviderType.CUSTOM_OPENAI -> emptyList()
    }

    /**
     * Ids the providers have shut down or never offered under that name (earlier app defaults
     * and quick picks), mapped to their replacement. Users whose settings still hold one would
     * otherwise get an error on every request.
     */
    private val RETIRED = mapOf(
        "claude-3-5-sonnet-20241022" to CLAUDE_TEXT,
        "claude-3-5-haiku-20241022" to "claude-haiku-4-5-20251001",
        "claude-3-opus-20240229" to "claude-opus-5-5",
        "gemini-2.0-flash" to GEMINI_TEXT,
        "gemini-1.5-pro" to GEMINI_TEXT,
        "gemini-3-pro-preview" to "gemini-3.1-pro-preview",
        "gemini-3.1-flash-lite-preview" to "gemini-3.1-flash-lite",
        "gemini-3.1-flash-image-preview" to GEMINI_IMAGE
    )

    /** [model] trimmed, with a retired id replaced; blank becomes the provider default. */
    fun resolve(provider: AiProviderType, model: String?): String {
        val clean = model?.trim().orEmpty()
        if (clean.isEmpty()) return provider.defaultModel
        return RETIRED[clean] ?: clean
    }
}
