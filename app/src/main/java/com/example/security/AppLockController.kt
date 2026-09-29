package com.example.security

import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide lock state, shared by the app shell and the settings screen.
 *
 * Starts locked; [isResolved] becomes true once the preference is read, and the app unlocks
 * immediately when the lock is disabled, so protected content is never shown before that.
 */
class AppLockController(
    private val preferences: UserPreferencesRepository,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _isResolved = MutableStateFlow(false)
    val isResolved: StateFlow<Boolean> = _isResolved.asStateFlow()

    @Volatile
    private var backgroundedAt = 0L

    init {
        scope.launch {
            if (!preferences.isBiometricLockEnabledNow()) _isUnlocked.value = true
            _isResolved.value = true
        }
    }

    fun unlock() {
        _isUnlocked.value = true
    }

    fun lockNow() {
        _isUnlocked.value = false
    }

    fun onAppBackgrounded() {
        backgroundedAt = clock()
    }

    fun onAppForegrounded() {
        val leftAt = backgroundedAt
        scope.launch {
            val lock = AutoLockPolicy.shouldLockOnReturn(
                lockEnabled = preferences.isBiometricLockEnabledNow(),
                timeoutMinutes = preferences.autoLockTimeoutMinutesNow(),
                backgroundedAtMillis = leftAt,
                nowMillis = clock()
            )
            if (lock) lockNow()
        }
    }

    fun setLockEnabled(enabled: Boolean) {
        scope.launch {
            preferences.setBiometricLockEnabled(enabled)
            if (!enabled) unlock()
        }
    }
}
