package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretaryGreetingTest {
    private val today = JalaliDate(1405, 7, 8)

    @Test
    fun countsTodaysOpenDoneAndOverdueTasks() {
        val text = SecretaryGreeting.build(
            listOf(
                TaskEntity(title = "a", dueDateJalali = "1405/07/08"),
                TaskEntity(title = "b", dueDateJalali = "1405/07/08"),
                TaskEntity(title = "c", dueDateJalali = "1405/07/08", isCompleted = true),
                TaskEntity(title = "late", dueDateJalali = "1405/07/01"),
                TaskEntity(title = "late but done", dueDateJalali = "1405/07/02", isCompleted = true),
                TaskEntity(title = "later", dueDateJalali = "1405/07/20")
            ),
            today
        )
        assertTrue(text, text.contains("**2** وظیفه باز و **1** انجام‌شده"))
        assertTrue(text, text.contains("**1** وظیفه عقب‌افتاده"))
        assertTrue(text, text.contains("۸ مهر ۱۴۰۵"))
    }

    @Test
    fun anEmptyDaySaysSoAndMentionsNoCounts() {
        val text = SecretaryGreeting.build(listOf(TaskEntity(title = "later", dueDateJalali = "1405/07/20")), today)
        assertTrue(text.contains("وظیفه‌ای ثبت نشده"))
        assertFalse(text.contains("عقب‌افتاده"))
    }
}
