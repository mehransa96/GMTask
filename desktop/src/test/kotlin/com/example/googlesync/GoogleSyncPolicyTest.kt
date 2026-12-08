package com.example.googlesync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSyncPolicyTest {
    @Test
    fun deleteGuardAsksOnlyForLargeOrUnusualBatches() {
        assertFalse(DeleteGuard.needsConfirmation(0, 10))
        assertFalse(DeleteGuard.needsConfirmation(3, 3)) // a few deletions are normal
        assertFalse(DeleteGuard.needsConfirmation(6, 100)) // 6%
        assertTrue(DeleteGuard.needsConfirmation(6, 10)) // 60%
        assertTrue(DeleteGuard.needsConfirmation(21, 10_000)) // too many at once
        assertTrue(DeleteGuard.needsConfirmation(5, 0))
    }

    @Test
    fun backoffDoublesAndIsCapped() {
        assertEquals(0L, SyncCadence.backoffMs(0))
        assertEquals(60_000L, SyncCadence.backoffMs(1))
        assertEquals(120_000L, SyncCadence.backoffMs(2))
        assertEquals(480_000L, SyncCadence.backoffMs(4))
        assertEquals(SyncCadence.MAX_BACKOFF_MS, SyncCadence.backoffMs(7))
        assertEquals(SyncCadence.MAX_BACKOFF_MS, SyncCadence.backoffMs(50))
    }

    @Test
    fun appOpenIsThrottledAndFailuresWaitOutTheBackoff() {
        val t = 10_000_000L
        assertFalse(SyncCadence.shouldRun(SyncTrigger.APP_OPEN, t, lastSuccessAt = t - 60_000, lastFailureAt = 0, consecutiveFailures = 0))
        assertTrue(SyncCadence.shouldRun(SyncTrigger.APP_OPEN, t, lastSuccessAt = t - 121_000, lastFailureAt = 0, consecutiveFailures = 0))
        assertFalse(SyncCadence.shouldRun(SyncTrigger.FOREGROUND_TICK, t, 0, lastFailureAt = t - 30_000, consecutiveFailures = 1))
        assertTrue(SyncCadence.shouldRun(SyncTrigger.FOREGROUND_TICK, t, 0, lastFailureAt = t - 61_000, consecutiveFailures = 1))
        assertTrue(SyncCadence.shouldRun(SyncTrigger.MANUAL, t, t, lastFailureAt = t, consecutiveFailures = 9))
    }

    @Test
    fun periodicIntervalFollowsAppState() {
        assertEquals(5 * 60_000L, SyncCadence.periodicIntervalMs(foreground = true, minimized = false))
        assertEquals(15 * 60_000L, SyncCadence.periodicIntervalMs(foreground = true, minimized = true))
        assertEquals(30 * 60_000L, SyncCadence.periodicIntervalMs(foreground = false, minimized = false))
    }

    @Test
    fun datesConvertBetweenJalaliAndGoogle() {
        assertEquals("2024-09-22", GoogleDates.jalaliToIsoDate("1403/07/01"))
        assertEquals("1403/07/01", GoogleDates.isoDateToJalali("2024-09-22T00:00:00.000Z"))
        assertNull(GoogleDates.jalaliToIsoDate("1403/13/40"))
        assertNull(GoogleDates.isoDateToJalali("garbage"))
        assertEquals("2024-09-22T00:00:00.000Z", GoogleDates.taskDueValue("2024-09-22"))
        assertEquals(1_727_000_000_000L, GoogleDates.parseRfc3339(GoogleDates.formatRfc3339(1_727_000_000_000L)))
        assertEquals(0L, GoogleDates.parseRfc3339("nope"))
        assertEquals(GoogleDates.parseRfc3339("2024-09-22T10:13:20Z"), GoogleDates.parseRfc3339("2024-09-22T12:13:20+02:00"))
    }
}
