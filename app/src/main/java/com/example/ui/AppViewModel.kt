package com.example.ui

import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreset

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.TaskEntity
import com.example.ui.navigation.LaunchAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * State owned by the app shell (MainActivity): theme, lock screen, secure-screen flag,
 * first-launch dialog, pending launch actions and the notification-permission trigger.
 * Navigation itself (current tab, open screens) lives in the NavController back stack.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer.from(application)
    private val preferences = container.preferences
    private val lock = container.appLock

    private val _launchAction = MutableStateFlow<LaunchAction?>(null)

    /** Set by a notification/widget intent; cleared by [consumeLaunchAction] once shown. */
    val launchAction: StateFlow<LaunchAction?> = _launchAction.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
    val persianDigits: StateFlow<Boolean> = preferences.persianDigits
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val themePreset: StateFlow<ThemePreset> = preferences.themePreset
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemePreset.DEFAULT)

    val isSecureScreenEnabled: StateFlow<Boolean> = preferences.secureScreen
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isFirstLaunchAuthDone: StateFlow<Boolean> = preferences.firstLaunchAuthDone
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val isAppUnlocked: StateFlow<Boolean> = lock.isUnlocked
    val isLockStateResolved: StateFlow<Boolean> = lock.isResolved

    val hasPendingReminders: StateFlow<Boolean> = container.taskRepository.getAllTasks()
        .map { tasks -> tasks.any { it.hasAlarm && !it.isCompleted } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    fun onLaunchAction(action: LaunchAction) {
        _launchAction.value = action
    }

    fun consumeLaunchAction() {
        _launchAction.value = null
    }

    fun onAuthenticated() = lock.unlock()

    fun onAppBackgrounded() = lock.onAppBackgrounded()

    fun onAppForegrounded() {
        container.todayClock.refresh()
        lock.onAppForegrounded()
    }

    fun setFirstLaunchAuthDone(done: Boolean) {
        viewModelScope.launch { preferences.setFirstLaunchAuthDone(done) }
    }

    fun loadTask(id: Long, onResult: (TaskEntity) -> Unit) {
        viewModelScope.launch { container.taskRepository.getTaskById(id)?.let(onResult) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
