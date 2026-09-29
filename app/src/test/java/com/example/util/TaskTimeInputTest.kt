package com.example.util

import com.example.util.TaskTimeInput.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskTimeInputTest {
    @Test
    fun blankMeansNoTime() {
        assertEquals(Result.Empty, TaskTimeInput.parse(""))
        assertEquals(Result.Empty, TaskTimeInput.parse("   "))
        assertEquals(Result.Empty, TaskTimeInput.parse(null))
    }

    @Test
    fun normalisesDigitsSeparatorsAndPadding() {
        assertEquals(Result.Valid("14:30"), TaskTimeInput.parse("14:30"))
        assertEquals(Result.Valid("14:30"), TaskTimeInput.parse("۱۴:۳۰"))
        assertEquals(Result.Valid("09:05"), TaskTimeInput.parse("۹:۵"))
        assertEquals(Result.Valid("08:15"), TaskTimeInput.parse(" 8.15 "))
        assertEquals(Result.Valid("21:00"), TaskTimeInput.parse("٢١٫٠٠"))
        assertEquals(Result.Valid("00:00"), TaskTimeInput.parse("0:0"))
        assertEquals(Result.Valid("23:59"), TaskTimeInput.parse("23:59"))
    }

    @Test
    fun rejectsAnythingElse() {
        listOf("24:00", "12:60", "abc", "1430", "14:", ":30", "14:30:00", "-1:10", "ساعت ۵").forEach {
            assertEquals(it, Result.Invalid, TaskTimeInput.parse(it))
        }
    }
}
