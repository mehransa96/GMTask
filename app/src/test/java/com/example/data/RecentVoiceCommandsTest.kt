package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentVoiceCommandsTest {

    @Test
    fun neverStoredShowsStarterExamples() {
        assertTrue(RecentVoiceCommands.decode(null).isNotEmpty())
    }

    @Test
    fun clearedListStaysEmpty() {
        // Regression: "[]" used to be replaced by the starter examples, so clearing never worked.
        assertTrue(RecentVoiceCommands.decode("[]").isEmpty())
        val cleared = RecentVoiceCommand.listToJsonString(emptyList())
        assertTrue(RecentVoiceCommands.decode(cleared).isEmpty())
    }

    @Test
    fun recordingMovesExistingCommandToTopAndCountsIt() {
        val a = RecentVoiceCommand(id = "a", commandText = "خرید نان", timestamp = 1, categoryHint = "خرید", executionCount = 1)
        val b = RecentVoiceCommand(id = "b", commandText = "جلسه تیم", timestamp = 2, categoryHint = "کاری", executionCount = 2)
        val result = RecentVoiceCommands.recordUsage(listOf(b, a), "  خرید نان ", null, nowMillis = 99)
        assertEquals(listOf("a", "b"), result.map { it.id })
        assertEquals(2, result.first().executionCount)
        assertEquals(99L, result.first().timestamp)
        assertEquals("خرید", result.first().categoryHint)
    }

    @Test
    fun newCommandGetsGuessedCategoryAndListIsCapped() {
        val many = (1..30).map { RecentVoiceCommand(id = "$it", commandText = "c$it") }
        val result = RecentVoiceCommands.recordUsage(many, "نوبت دکتر فردا", null, nowMillis = 5)
        assertEquals(RecentVoiceCommands.MAX_ENTRIES, result.size)
        assertEquals("نوبت دکتر فردا", result.first().commandText)
        assertEquals("سلامت", result.first().categoryHint)
    }

    @Test
    fun blankInputIsIgnored() {
        val list = listOf(RecentVoiceCommand(id = "x", commandText = "x"))
        assertEquals(list, RecentVoiceCommands.recordUsage(list, "   ", null, 1))
    }

    @Test
    fun jsonRoundTrip() {
        val list = listOf(RecentVoiceCommand(id = "1", commandText = "تماس با علی", timestamp = 7, categoryHint = "تماس", executionCount = 3))
        assertEquals(list, RecentVoiceCommands.decode(RecentVoiceCommand.listToJsonString(list)))
    }
}
