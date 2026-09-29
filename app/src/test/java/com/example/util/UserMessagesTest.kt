package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserMessagesTest {
    @Test
    fun persianMessagesAreShown() {
        val e = IllegalArgumentException("فایل پشتیبان خراب است.")
        assertEquals("فایل پشتیبان خراب است.", UserMessages.of(e, "fallback"))
    }

    @Test
    fun libraryMessagesFallBack() {
        assertEquals("خطا", UserMessages.of(RuntimeException("An internal error has occurred. [ 7: ]"), "خطا"))
        assertEquals("خطا", UserMessages.of(java.io.IOException("ENOENT (No such file or directory)"), "خطا"))
    }

    @Test
    fun missingOrBlankMessagesFallBack() {
        assertEquals("خطا", UserMessages.of(null, "خطا"))
        assertEquals("خطا", UserMessages.of(RuntimeException(), "خطا"))
        assertEquals("خطا", UserMessages.of(RuntimeException("   "), "خطا"))
    }

    @Test
    fun detectsPersianIncludingDigitsAndMixedText() {
        assertTrue(UserMessages.containsPersian("کد ۴۰۱"))
        assertTrue(UserMessages.containsPersian("Firebase: کلید نامعتبر"))
        assertFalse(UserMessages.containsPersian("HTTP 401 Unauthorized"))
    }
}
