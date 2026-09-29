package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSecretaryTest {
    private val today = JalaliDate(1403, 7, 10)

    @Test
    fun alwaysAnswersAsAssistantWithContent() {
        val tasks = listOf(TaskEntity(title = "گزارش", dueDateJalali = "1403/07/10"))
        listOf("سلام", "کارهای امروز چیه؟", "خسته‌ام", "", "random english").forEach { input ->
            val reply = LocalSecretary.respond(input, tasks, tasks, emptyList(), today)
            assertEquals(ChatRole.ASSISTANT, reply.role)
            assertTrue(input, reply.content.isNotBlank())
        }
    }

    @Test
    fun creativeAdviceMentionsTheTopTaskAndOverdueCount() {
        val todays = listOf(TaskEntity(title = "طراحی لوگو", dueDateJalali = "1403/07/10"))
        assertTrue(LocalSecretary.creativeAdvice("اهمال‌کاری", todays, emptyList()).contains("طراحی لوگو"))
        val overdue = listOf(TaskEntity(title = "x", dueDateJalali = "1403/07/01"))
        assertTrue(LocalSecretary.creativeAdvice("عمومی", emptyList(), overdue).contains("${overdue.size} وظیفه معوقه"))
    }
}
