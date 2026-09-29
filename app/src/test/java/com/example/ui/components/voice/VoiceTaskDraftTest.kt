package com.example.ui.components.voice

import com.example.ai.AiTaskSuggestion
import com.example.calendar.JalaliDate
import com.example.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTaskDraftTest {
    private val selectedDay = JalaliDate(1403, 8, 5)

    private fun suggestion(
        title: String = "جلسه",
        date: String = "1403/07/11",
        time: String = "16:00",
        hasAlarm: Boolean = true,
        category: String = "کاری"
    ) = AiTaskSuggestion(title, date, time, TaskPriority.HIGH, hasAlarm, category, "")

    @Test
    fun suggestionIsSanitised() {
        val d = VoiceTaskDraft.from(suggestion(date = "1402/12/30", time = "۰۹:۰۵"), selectedDay)
        assertEquals("1403/08/05", d.dateJalali) // invalid (non-leap) date falls back to the selected day
        assertEquals("09:05", d.time)
        assertTrue(d.hasAlarm)
    }

    @Test
    fun noTimeMeansNoAlarm() {
        val d = VoiceTaskDraft.from(suggestion(time = "", hasAlarm = true), selectedDay)
        assertNull(d.time)
        assertFalse(d.hasAlarm)
        assertFalse(d.toTask("", null)!!.hasAlarm)
        assertEquals(d, d.toggleAlarm()) // cannot enable a reminder without a time
    }

    @Test
    fun pickingATimeEnablesTheReminder() {
        val d = VoiceTaskDraft.from(suggestion(time = ""), selectedDay).withTime(7, 5)
        assertEquals("07:05", d.time)
        assertTrue(d.hasAlarm)
        val off = d.toggleAlarm()
        assertFalse(off.hasAlarm)
        assertFalse(d.withoutTime().hasAlarm)
    }

    @Test
    fun blankTitleCannotBeSaved() {
        val d = VoiceTaskDraft.from(suggestion(), selectedDay).withTitle("   ")
        assertFalse(d.canSave)
        assertNull(d.toTask("", null))
    }

    @Test
    fun toTaskCopiesFields() {
        val task = VoiceTaskDraft.from(suggestion(title = "  جلسه با تیم  "), selectedDay)
            .withDate(JalaliDate(1403, 9, 1))
            .toTask("ثبت شده با گفتار", "#3B82F6")!!
        assertEquals("جلسه با تیم", task.title)
        assertEquals("1403/09/01", task.dueDateJalali)
        assertEquals("16:00", task.dueTime)
        assertEquals(TaskPriority.HIGH, task.priority)
        assertEquals("#3B82F6", task.categoryColor)
        assertTrue(task.hasAlarm)
    }

    @Test
    fun priorityAndCategoryCycle() {
        var d = VoiceTaskDraft.from(suggestion(), selectedDay)
        d = d.cyclePriority()
        assertEquals(TaskPriority.URGENT, d.priority)
        assertEquals(TaskPriority.LOW, d.cyclePriority().priority)

        val unknown = VoiceTaskDraft.from(suggestion(category = "سفر"), selectedDay)
        assertEquals("کاری", unknown.cycleCategory().category) // unknown restarts at the first option
        val last = VoiceTaskDraft.from(suggestion(category = "عمومی"), selectedDay)
        assertEquals("کاری", last.cycleCategory().category)
    }

    @Test
    fun pickerStartsAtTheCurrentTimeOrTen() {
        assertEquals(16 to 30, VoiceTaskDraft.pickerStart("16:30"))
        assertEquals(10 to 0, VoiceTaskDraft.pickerStart(null))
        assertEquals(10 to 0, VoiceTaskDraft.pickerStart("bad"))
    }
}
