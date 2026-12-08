package com.example.googlesync

/**
 * Guards against a sync that would delete a large part of the user's data at once, which is far
 * more often a bug, a wrong account or an emptied list than a real intent. Such a batch is held
 * back and the user is asked to confirm it.
 */
object DeleteGuard {
    /** Above this many deletions in one round, always ask. */
    const val MAX_SILENT_DELETES = 20
    /** Below this many deletions, never ask (deleting 2 of 3 tasks is normal). */
    const val MIN_DELETES_TO_CHECK = 5
    /** Share of all linked items that may disappear in one round without asking. */
    const val MAX_SILENT_SHARE = 0.3

    fun needsConfirmation(deletions: Int, linkedTotal: Int): Boolean = when {
        deletions <= 0 -> false
        deletions > MAX_SILENT_DELETES -> true
        deletions < MIN_DELETES_TO_CHECK -> false
        linkedTotal <= 0 -> true
        else -> deletions.toDouble() / linkedTotal > MAX_SILENT_SHARE
    }
}

/** Why a sync round is being considered. */
enum class SyncTrigger { APP_OPEN, LOCAL_EDIT, FOREGROUND_TICK, BACKGROUND, MANUAL }

/**
 * When Google sync runs, chosen to stay light: each round only reads what changed (sync tokens /
 * `updatedMin`), usually 2–4 small requests, and rounds are spaced so an open app or a phone in
 * a pocket never keeps the network or the CPU busy.
 */
object SyncCadence {
    /** Opening or returning to the app syncs, but not more than once in this window. */
    const val APP_OPEN_MIN_GAP_MS = 2 * 60_000L
    /** Local edits are sent this long after the last keystroke/change, batched together. */
    const val EDIT_DEBOUNCE_MS = 5_000L
    /** While the app is open and in front. */
    const val FOREGROUND_INTERVAL_MS = 5 * 60_000L
    /** Desktop window minimised or hidden in the tray. */
    const val MINIMIZED_INTERVAL_MS = 15 * 60_000L
    /** Android background job (WorkManager, network required, battery not low). */
    const val BACKGROUND_INTERVAL_MS = 30 * 60_000L
    /** First retry delay after a failure; doubles each time up to [MAX_BACKOFF_MS]. */
    const val FIRST_BACKOFF_MS = 60_000L
    const val MAX_BACKOFF_MS = 60 * 60_000L

    /**
     * Whether a round should start now. Manual syncs always run; everything else waits out the
     * backoff after failures, and app-open rounds also respect [APP_OPEN_MIN_GAP_MS].
     */
    fun shouldRun(
        trigger: SyncTrigger,
        now: Long,
        lastSuccessAt: Long,
        lastFailureAt: Long,
        consecutiveFailures: Int
    ): Boolean {
        if (trigger == SyncTrigger.MANUAL) return true
        if (consecutiveFailures > 0 && now < lastFailureAt + backoffMs(consecutiveFailures)) return false
        return when (trigger) {
            SyncTrigger.APP_OPEN -> now - lastSuccessAt >= APP_OPEN_MIN_GAP_MS
            else -> true
        }
    }

    /** 1, 2, 4, 8 … minutes, capped at one hour. */
    fun backoffMs(consecutiveFailures: Int): Long {
        if (consecutiveFailures <= 0) return 0L
        val shift = (consecutiveFailures - 1).coerceAtMost(6)
        return (FIRST_BACKOFF_MS shl shift).coerceAtMost(MAX_BACKOFF_MS)
    }

    /** The periodic interval for the current state of the app. */
    fun periodicIntervalMs(foreground: Boolean, minimized: Boolean): Long = when {
        foreground && !minimized -> FOREGROUND_INTERVAL_MS
        foreground -> MINIMIZED_INTERVAL_MS
        else -> BACKGROUND_INTERVAL_MS
    }
}
