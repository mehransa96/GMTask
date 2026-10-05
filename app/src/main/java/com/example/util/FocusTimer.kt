package com.example.util

import com.example.calendar.PersianText
import java.util.Locale

/**
 * A focus (Pomodoro) countdown as plain state, driven by wall-clock time so it stays right when
 * the screen sleeps or the app is in the background for a while.
 */
data class FocusTimer(
    val durationMs: Long,
    /** Wall-clock time the current run ends, while running. */
    val endsAt: Long? = null,
    /** Time left while paused or not started. */
    val pausedRemainingMs: Long = durationMs
) {
    val isRunning: Boolean get() = endsAt != null

    fun remainingMs(now: Long): Long = (endsAt?.let { it - now } ?: pausedRemainingMs).coerceIn(0, durationMs)

    fun isFinished(now: Long): Boolean = remainingMs(now) == 0L

    /** 0f at the start, 1f when the time is up. */
    fun progress(now: Long): Float = if (durationMs == 0L) 1f else 1f - remainingMs(now).toFloat() / durationMs

    fun start(now: Long): FocusTimer = if (isRunning || isFinished(now)) this else copy(endsAt = now + pausedRemainingMs)

    fun pause(now: Long): FocusTimer = if (!isRunning) this else copy(endsAt = null, pausedRemainingMs = remainingMs(now))

    fun reset(): FocusTimer = FocusTimer(durationMs)

    companion object {
        /** Durations offered in the timer, in minutes. */
        val PRESETS_MIN = listOf(15, 25, 50)

        fun ofMinutes(minutes: Int): FocusTimer = FocusTimer(minutes * 60_000L)

        /** "۲۴:۵۹" (or "۱:۰۵:۰۰" past an hour). */
        fun formatFa(ms: Long): String {
            val total = (ms + 999) / 1000
            val h = total / 3600
            val m = (total % 3600) / 60
            val s = total % 60
            val text = if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
            return PersianText.toPersianDigits(text)
        }
    }
}
