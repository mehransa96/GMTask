package com.example.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLockPolicyTest {
    private val minute = 60_000L

    @Test
    fun disabledLockNeverLocks() {
        assertFalse(AutoLockPolicy.shouldLockOnReturn(false, 0, 1_000, 10 * minute))
    }

    @Test
    fun zeroTimeoutLocksOnEveryReturn() {
        assertTrue(AutoLockPolicy.shouldLockOnReturn(true, 0, 1_000, 1_000))
    }

    @Test
    fun respectsTimeout() {
        assertFalse(AutoLockPolicy.shouldLockOnReturn(true, 5, 0 + 1, 4 * minute))
        assertTrue(AutoLockPolicy.shouldLockOnReturn(true, 5, 1, 5 * minute + 1))
    }

    @Test
    fun neverBackgroundedDoesNotLock() {
        assertFalse(AutoLockPolicy.shouldLockOnReturn(true, 0, 0, 10 * minute))
    }

    @Test
    fun clockMovedBackwardsLocks() {
        assertTrue(AutoLockPolicy.shouldLockOnReturn(true, 30, 10 * minute, 5 * minute))
    }
}
