package com.example.worker

import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTimeTest {
    private val tehran = ZoneId.of("Asia/Tehran")

    @Test
    fun usesDueTimeInDeviceZone() {
        val task = TaskEntity(title = "t", dueDateJalali = "1405/07/07", dueTime = "14:30", hasAlarm = true)
        val expected = ZonedDateTime.of(2026, 9, 29, 14, 30, 0, 0, tehran).toInstant().toEpochMilli()
        assertEquals(expected, ReminderTime.triggerAtMillis(task, tehran))
    }

    @Test
    fun defaultsToNineWhenNoTime() {
        val task = TaskEntity(title = "t", dueDateJalali = "1404/01/01", hasAlarm = true)
        val expected = ZonedDateTime.of(2025, 3, 21, 9, 0, 0, 0, tehran).toInstant().toEpochMilli()
        assertEquals(expected, ReminderTime.triggerAtMillis(task, tehran))
    }

    @Test
    fun parsesPersianDigitsAndRejectsGarbage() {
        assertEquals(LocalTime.of(8, 5), ReminderTime.parseTime("۰۸:۰۵"))
        assertNull(ReminderTime.parseTime("25:00"))
        assertNull(ReminderTime.parseTime("ساعت ۴"))
        assertNull(ReminderTime.triggerAtMillis(TaskEntity(title = "t", dueDateJalali = "bad"), tehran))
    }
}
