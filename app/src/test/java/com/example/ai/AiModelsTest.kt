package com.example.ai

import com.example.data.AiProviderType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelsTest {
    @Test
    fun retiredDefaultsSavedByOlderVersionsAreUpgraded() {
        assertEquals(AiModels.CLAUDE_TEXT, AiModels.resolve(AiProviderType.CLAUDE_COMPATIBLE, "claude-3-5-sonnet-20241022"))
        assertEquals(AiModels.GEMINI_TEXT, AiModels.resolve(AiProviderType.GEMINI, " gemini-2.0-flash "))
        assertEquals(AiModels.GEMINI_IMAGE, AiModels.resolve(AiProviderType.GEMINI, "gemini-3.1-flash-image-preview"))
    }

    @Test
    fun userChoicesAndBlanks() {
        assertEquals("my-local-llm", AiModels.resolve(AiProviderType.CUSTOM_OPENAI, "my-local-llm"))
        assertEquals("gemini-3.5-flash", AiModels.resolve(AiProviderType.GEMINI, "gemini-3.5-flash"))
        AiProviderType.entries.forEach { assertEquals(it.defaultModel, AiModels.resolve(it, "  ")) }
        AiProviderType.entries.forEach { assertEquals(it.defaultModel, AiModels.resolve(it, null)) }
    }

    @Test
    fun suggestionsStartWithTheDefaultAndContainNoRetiredIds() {
        AiProviderType.entries.filter { it != AiProviderType.CUSTOM_OPENAI }.forEach { p ->
            val list = AiModels.suggestions(p)
            assertEquals(p.defaultModel, list.first())
            list.forEach { id -> assertEquals("$p/$id", id, AiModels.resolve(p, id)) }
        }
        assertTrue(AiModels.suggestions(AiProviderType.CUSTOM_OPENAI).isEmpty())
    }
}
