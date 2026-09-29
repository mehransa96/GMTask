package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.TaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * State owned by the app shell (MainActivity): navigation tab, theme, lock screen, secure-screen
 * flag, first-launch dialog and the notification-permission trigger.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer.from(application)
    private val preferences = container.preferences
    private val lock = container.appLock

    private val _currentTab = MutableStateFlow(MainTab.TASKS)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    val isDarkTheme: StateFlow<Boolean> = preferences.darkTheme
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isSecureScreenEnabled: StateFlow<Boolean> = preferences.secureScreen
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isFirstLaunchAuthDone: StateFlow<Boolean> = preferences.firstLaunchAuthDone
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val isAppUnlocked: StateFlow<Boolean> = lock.isUnlocked
    val isLockStateResolved: StateFlow<Boolean> = lock.isResolved

    val hasPendingReminders: StateFlow<Boolean> = container.taskRepository.getAllTasks()
        .map { tasks -> tasks.any { it.hasAlarm && !it.isCompleted } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    fun setTab(tab: MainTab) {
        _currentTab.value = tab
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
