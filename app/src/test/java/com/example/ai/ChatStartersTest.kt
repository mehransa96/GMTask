package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatStartersTest {
    private val today = JalaliDate(1405, 7, 13)
    private fun t(offset: Int, done: Boolean = false) = TaskEntity(title = "t", dueDateJalali = today.plusDays(offset).formatNumeric(false), isCompleted = done)

    @Test
    fun startersFollowTheTasks() {
        val starters = ChatStarters.build(listOf(t(-2), t(-1), t(0), t(1), t(0, done = true)), today)
        assertEquals("۲ کار عقب‌افتاده را مرور کن", starters[0].label)
        assertEquals("برنامه ۱ کار امروز را ساعت‌به‌ساعت بچین", starters[1].label)
        assertTrue(starters.size <= 4)
        assertEquals(starters.size, starters.map { it.prompt }.toSet().size)
    }

    @Test
    fun aNewInstallGetsTheDefaults() {
        assertEquals(ChatStarters.DEFAULT, ChatStarters.build(emptyList(), today))
    }

    @Test
    fun everyPromptIsAnsweredByTheLocalSecretary() {
        // The secretary answers by keywords; each prompt must hit one of its topics.
        val keywords = listOf("برنامه", "آیزنهاور", "معوقه", "فردا", "گزارش")
        val prompts = (ChatStarters.DEFAULT + ChatStarters.build(listOf(t(-1), t(0), t(0), t(1), t(0, true)), today)).map { it.prompt }
        assertTrue(prompts.all { p -> keywords.any { p.contains(it) } })
    }

    @Test
    fun conversationExportIsPlainText() {
        val text = conversationText(listOf(
            AssistantChatMessage(role = ChatRole.USER, content = "سلام"),
            AssistantChatMessage(role = ChatRole.ASSISTANT, content = "**درود**؛ امروز ۲ کار داری.")
        ))
        assertEquals("👤 من:\nسلام\n\n✨ دستیار:\nدرود؛ امروز ۲ کار داری.", text)
    }
}
