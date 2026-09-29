package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.sync.SyncStatus
import com.example.util.TaskBackupManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Settings screen: appearance, security, cloud sync and JSON backup. */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer.from(application)
    private val preferences = container.preferences
    private val repository = container.taskRepository
    private val syncManager = container.syncManager

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    val isDarkTheme = preferences.darkTheme.state(false)
    val isTwoColumnLayout = preferences.twoColumnLayout.state(false)
    val fontScale = preferences.fontScale.state(1.0f)
    val isBiometricLockEnabled = preferences.biometricLockEnabled.state(false)
    val autoLockTimeoutMinutes = preferences.autoLockTimeoutMinutes.state(0)
    val isSecureScreenEnabled = preferences.secureScreen.state(false)
    val isSoundEffectEnabled = preferences.soundEffects.state(true)
    val syncStatus: StateFlow<SyncStatus> = syncManager.syncStatus

    fun setDarkTheme(enabled: Boolean) = launch { preferences.setDarkTheme(enabled) }
    fun setTwoColumnLayout(enabled: Boolean) = launch { preferences.setTwoColumnLayout(enabled) }
    fun setFontScale(scale: Float) = launch { preferences.setFontScale(scale) }
    fun setAutoLockTimeoutMinutes(minutes: Int) = launch { preferences.setAutoLockTimeoutMinutes(minutes) }
    fun setSecureScreenEnabled(enabled: Boolean) = launch { preferences.setSecureScreen(enabled) }
    fun setSoundEffectEnabled(enabled: Boolean) = launch { preferences.setSoundEffects(enabled) }

    fun setBiometricLock(enabled: Boolean) = container.appLock.setLockEnabled(enabled)
    fun lockAppNow() = container.appLock.lockNow()

    fun syncNow() = launch { syncManager.syncNow() }
    fun setAutoSyncEnabled(enabled: Boolean) = syncManager.setAutoSyncEnabled(enabled)

    fun backupToCloud(onComplete: (Boolean, String) -> Unit) = launch {
        val result = syncManager.backupToCloud()
        onComplete(result.isSuccess, result.fold({ "پشتیبان‌گیری ابری با موفقیت انجام شد." }, { it.message ?: "خطا در ارتباط با سرور ابری" }))
    }

    fun restoreFromCloud(onComplete: (Boolean, String) -> Unit) = launch {
        val result = syncManager.restoreFromCloud()
        onComplete(result.isSuccess, result.fold({ "اطلاعات با موفقیت از فضای ابری بازیابی شد." }, { it.message ?: "خطا در بازیابی اطلاعات" }))
    }

    suspend fun exportTasksToJson(): String = TaskBackupManager.exportTasksToJson(repository.getAllTasksSync())

    suspend fun importTasksFromJson(jsonString: String, replaceExisting: Boolean): Result<Int> = try {
        val parsed = TaskBackupManager.parseTasksFromJson(jsonString)
        if (parsed.isEmpty()) {
            Result.failure(IllegalArgumentException("هیچ وظیفه‌ای در فایل برای وارد کردن یافت نشد."))
        } else {
            Result.success(repository.importTasks(parsed, replaceExisting))
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(e)
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
