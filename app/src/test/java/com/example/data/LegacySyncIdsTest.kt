package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LegacySyncIdsTest {
    @Test
    fun sameLegacyRowOnTwoDevicesConverges() {
        assertEquals(
            LegacySyncIds.forTask(5, "خرید نان", "1403/07/01"),
            LegacySyncIds.forTask(5, "خرید نان", "1403/07/01")
        )
    }

    @Test
    fun differentRowsWithSameLocalIdStaySeparate() {
        assertNotEquals(
            LegacySyncIds.forTask(5, "خرید نان", "1403/07/01"),
            LegacySyncIds.forTask(5, "جلسه", "1403/07/01")
        )
        assertNotEquals(
            LegacySyncIds.forNote(1, "1403/07/01", "a"),
            LegacySyncIds.forNote(1, "1403/07/01", "b")
        )
    }
}
