package com.example.ai

import com.example.ai.ChatTurns.ASSISTANT
import com.example.ai.ChatTurns.USER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTurnsTest {
    @Test
    fun dropsTheMessageBeingSentWhenItIsAlreadyStored() {
        val history = listOf(USER to "سلام", ASSISTANT to "درود", USER to "کارهای امروز؟")
        assertEquals(listOf(USER to "سلام", ASSISTANT to "درود"), ChatTurns.normalize(history, "کارهای امروز؟"))
    }

    @Test
    fun startsWithUserAlternatesAndEndsWithAssistant() {
        val history = listOf(
            ASSISTANT to "خوش آمدید", USER to "الف", USER to "ب", ASSISTANT to "پاسخ", ASSISTANT to "ادامه", USER to "بی‌پاسخ"
        )
        val turns = ChatTurns.normalize(history, "جدید")
        assertEquals(listOf(USER to "الف\n\nب", ASSISTANT to "پاسخ\n\nادامه"), turns)
        assertTrue(turns.zipWithNext().all { (a, b) -> a.first != b.first })
    }

    @Test
    fun mapsUnknownRolesToAssistantAndSkipsBlankTurns() {
        val history = listOf(USER to "  ", "user" to "سؤال", "model" to "جواب", ASSISTANT to "")
        assertEquals(listOf(USER to "سؤال", ASSISTANT to "جواب"), ChatTurns.normalize(history, "بعدی"))
    }

    @Test
    fun emptyAndAssistantOnlyHistoriesBecomeEmpty() {
        assertEquals(emptyList<Pair<String, String>>(), ChatTurns.normalize(emptyList(), "x"))
        assertEquals(emptyList<Pair<String, String>>(), ChatTurns.normalize(listOf(ASSISTANT to "سلام"), "x"))
    }
}
