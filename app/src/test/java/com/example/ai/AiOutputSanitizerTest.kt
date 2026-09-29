package com.example.ai

import com.example.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiOutputSanitizerTest {
    @Test
    fun invalidModelDatesFallBack() {
        assertEquals("1403/12/30", AiOutputSanitizer.date("1403/12/30", "1404/01/01")) // 1403 is leap
        assertEquals("1403/12/30", AiOutputSanitizer.date("۱۴۰۳/۱۲/۳۰", "x"))
        assertEquals("fallback", AiOutputSanitizer.date("1402/12/30", "fallback")) // not leap
        assertEquals("fallback", AiOutputSanitizer.date("tomorrow", "fallback"))
        assertEquals("fallback", AiOutputSanitizer.date(null, "fallback"))
    }

    @Test
    fun timesAreNormalised() {
        assertEquals("09:05", AiOutputSanitizer.time("9:5"))
        assertEquals("16:00", AiOutputSanitizer.time("۱۶:۰۰"))
        assertNull(AiOutputSanitizer.time("24:00"))
        assertNull(AiOutputSanitizer.time(""))
    }

    @Test
    fun enumsAndTitles() {
        assertEquals(TaskPriority.URGENT, AiOutputSanitizer.priority(" urgent "))
        assertEquals(TaskPriority.MEDIUM, AiOutputSanitizer.priority("critical"))
        assertEquals("خرید نان", AiOutputSanitizer.title("  خرید \n نان ", "x"))
        assertEquals("ورودی", AiOutputSanitizer.title("", "ورودی"))
        assertEquals(AiOutputSanitizer.MAX_TITLE_LENGTH, AiOutputSanitizer.title("a".repeat(500), "x").length)
        assertEquals("عمومی", AiOutputSanitizer.category("x".repeat(80)))
    }

    @Test
    fun errorsAreLocalizedAndNeverRaw() {
        assertEquals(
            "کلید API نامعتبر است؛ آن را در تنظیمات هوش مصنوعی بررسی کنید.",
            AiErrors.userMessage(IllegalStateException("خطا در ارتباط با سرور هوش مصنوعی (401): {secret body}"))
        )
        assertEquals(
            "سرویس هوش مصنوعی در دسترس نبود؛ از پردازش محلی استفاده شد.",
            AiErrors.userMessage(RuntimeException("java.lang.NullPointerException at Foo.kt:12"))
        )
    }
}
