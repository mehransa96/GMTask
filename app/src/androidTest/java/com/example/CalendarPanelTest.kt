package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.calendar.JalaliCalendar
import com.example.googlesync.CalendarBook
import com.example.googlesync.KeepTransfer
import com.example.ui.designsystem.CalendarPanel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CalendarPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun offlineCalendarDraftSurvivesSerialization() {
        val day = JalaliCalendar.now()
        val raw = mutableStateOf<String?>(null)
        compose.setContent {
            MaterialTheme {
                Column {
                    CalendarPanel(day, raw.value) { raw.value = it.encode() }
                }
            }
        }
        compose.onNode(hasText("تقویم گوگل", substring = true)).performClick()
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("خرید")
        compose.onNodeWithText("ذخیره برای همگام‌سازی").performScrollTo().performClick()
        compose.runOnIdle {
            val event = CalendarBook.decode(raw.value).entries.single()
            assertEquals(day.toLocalDate(), event.first)
            assertEquals("خرید", event.pending)
        }
    }

    @Test fun takeoutPlainTextRemainsAnUnsavedNote() {
        val draft = KeepTransfer.draft("""{"title":"کار","textContent":"فردا"}""".byteInputStream())
        assertEquals("فردا", draft.content)
        assertEquals(0L, draft.id)
    }
}
