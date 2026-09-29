package com.example.util

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime

/**
 * App-wide "today" in the Jalali calendar. Rolls over at local midnight and can be refreshed
 * when the app returns to the foreground (the device may have slept through midnight, or the
 * time zone may have changed). Shared by every screen so they never disagree on the date.
 */
class TodayClock(
    scope: CoroutineScope,
    private val now: () -> JalaliDate = JalaliCalendar::now
) {
    private val _today = MutableStateFlow(now())
    val today: StateFlow<JalaliDate> = _today.asStateFlow()

    init {
        scope.launch {
            while (true) {
                val current = LocalDateTime.now()
                val nextMidnight = current.toLocalDate().plusDays(1).atStartOfDay()
                delay(Duration.between(current, nextMidnight).toMillis() + ROLLOVER_GRACE_MS)
                refresh()
            }
        }
    }

    fun refresh() {
        val value = now()
        if (value != _today.value) _today.value = value
    }

    private companion object {
        const val ROLLOVER_GRACE_MS = 1_000L
    }
}
