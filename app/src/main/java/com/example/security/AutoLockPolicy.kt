package com.example.security

/**
 * Pure auto-lock decision: lock again when the app returns after being in the background for at
 * least the configured timeout (0 minutes = lock on every return).
 */
object AutoLockPolicy {
    fun shouldLockOnReturn(lockEnabled: Boolean, timeoutMinutes: Int, backgroundedAtMillis: Long, nowMillis: Long): Boolean {
        if (!lockEnabled || backgroundedAtMillis <= 0L) return false
        val elapsed = nowMillis - backgroundedAtMillis
        // A clock moved backwards must not be a way around the lock.
        if (elapsed < 0) return true
        return elapsed >= timeoutMinutes.coerceAtLeast(0) * 60_000L
    }
}
