package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsTest {
    @Test
    fun parsesLenientlyAndDropsDuplicates() {
        assertEquals(listOf("کاری", "ایده", "پروژه آلفا"), Tags.parse(" #کاری، ایده ,,  پروژه   آلفا , كاري "))
        assertEquals(emptyList<String>(), Tags.parse("  , ، "))
        assertEquals("کاری, ایده", Tags.format(listOf("#کاری", "ایده", "کاری")))
    }

    @Test
    fun matchesWholeTagsIgnoringLetterVariants() {
        assertTrue(Tags.has("کاری, ایده", "#كاري"))
        assertFalse("substring is not a tag", Tags.has("کارهای خانه", "کار"))
    }

    @Test
    fun countsMostUsedFirst() {
        assertEquals(listOf("کاری" to 3, "ایده" to 1, "سفر" to 1), Tags.counts(listOf("کاری, سفر", "کاری", "ایده, کاری", "")))
    }
}
