package com.example.data

import com.example.ai.AiModels

/** AI providers the app can talk to. Default models live in [AiModels]. */
enum class AiProviderType(val displayNameFa: String, val defaultBaseUrl: String, val defaultModel: String) {
    GEMINI("Google Gemini (AI Studio)", "https://generativelanguage.googleapis.com", AiModels.GEMINI_TEXT),
    OPENAI("OpenAI (ChatGPT)", "https://api.openai.com/v1", AiModels.OPENAI_TEXT),
    OPENROUTER("OpenRouter (چندمدلی)", "https://openrouter.ai/api/v1", AiModels.OPENROUTER_TEXT),
    CLAUDE_COMPATIBLE("Anthropic Claude", "https://api.anthropic.com/v1", AiModels.CLAUDE_TEXT),
    CUSTOM_OPENAI("سفارشی (OpenAI Compatible)", "https://api.openai.com/v1", "custom-model")
}
