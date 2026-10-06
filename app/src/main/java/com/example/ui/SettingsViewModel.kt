package com.example.ui

import androidx.annotation.StringRes
import com.example.R
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreset

import com.example.util.UserMessages
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.sync.SyncStatus
import com.example.util.BoundedRead
import com.example.util.TaskBackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings screen: appearance, security, cloud sync and JSON backup. */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    /** User-facing copy comes from resources (translations, no literals in logic). */
    private fun text(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)
    private val container = AppContainer.from(application)
    private val preferences = container.preferences
    private val repository = container.taskRepository
    private val syncManager = container.syncManager

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    val themeMode = preferences.themeMode.state(ThemeMode.SYSTEM)
    val themePreset = preferences.themePreset.state(ThemePreset.DEFAULT)
    val isTwoColumnLayout = preferences.twoColumnLayout.state(false)
    val persianDigits = preferences.persianDigits.state(false)
    val fontScale = preferences.fontScale.state(1.0f)
    val isBiometricLockEnabled = preferences.biometricLockEnabled.state(false)
    val autoLockTimeoutMinutes = preferences.autoLockTimeoutMinutes.state(0)
    val isSecureScreenEnabled = preferences.secureScreen.state(false)
    val isSoundEffectEnabled = preferences.soundEffects.state(true)
    val syncStatus: StateFlow<SyncStatus> = syncManager.syncStatus

    fun setThemeMode(mode: ThemeMode) = launch { preferences.setThemeMode(mode) }
    fun setThemePreset(preset: ThemePreset) = launch { preferences.setThemePreset(preset) }
    fun setTwoColumnLayout(enabled: Boolean) = launch { preferences.setTwoColumnLayout(enabled) }
    fun setPersianDigits(enabled: Boolean) = launch { preferences.setPersianDigits(enabled) }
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
        onComplete(result.isSuccess, result.fold({ text(R.string.settings_view_model_01) }, { UserMessages.of(it, text(R.string.settings_view_model_02)) }))
    }

    fun restoreFromCloud(onComplete: (Boolean, String) -> Unit) = launch {
        val result = syncManager.restoreFromCloud()
        onComplete(result.isSuccess, result.fold({ text(R.string.settings_view_model_03) }, { UserMessages.of(it, text(R.string.settings_view_model_04)) }))
    }

    suspend fun exportTasksToJson(): String =
        TaskBackupManager.exportTasksToJson(repository.getAllTasksSync(), notes = repository.getAllNotesSync())

    /** A parsed backup waiting for the user to choose merge or replace. */
    data class PendingImport(val json: String, val taskCount: Int, val noteCount: Int = 0)

    /**
     * Validates backup text off the main thread. Returns the pending import, or a
     * user-facing error message.
     */
    suspend fun previewBackup(json: String): Result<PendingImport> = withContext(Dispatchers.Default) {
        try {
            val backup = TaskBackupManager.parseBackup(json)
            if (backup.tasks.isEmpty() && backup.notes.isEmpty()) {
                Result.failure(IllegalArgumentException(text(R.string.settings_view_model_05)))
            } else {
                Result.success(PendingImport(json, backup.tasks.size, backup.notes.size))
            }
        } catch (e: IllegalArgumentException) {
            Result.failure(IllegalArgumentException(text(R.string.settings_view_model_06), e))
        }
    }

    /**
     * Reads a backup file chosen with the system picker (on the IO dispatcher). Reading stops at
     * [TaskBackupManager.MAX_BACKUP_BYTES]: picking a large unrelated file (a video) used to read
     * all of it into memory and crash the app.
     */
    suspend fun readBackupFile(uri: Uri): Result<PendingImport> {
        var tooLarge = false
        val content = withContext(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = BoundedRead.readAtMost(input, TaskBackupManager.MAX_BACKUP_BYTES)
                    if (bytes == null) { tooLarge = true; null } else String(bytes, Charsets.UTF_8)
                }
            }.getOrNull()
        }
        return when {
            tooLarge -> Result.failure(IllegalStateException(text(R.string.settings_view_model_07)))
            content == null -> Result.failure(IllegalStateException(text(R.string.settings_view_model_08)))
            content.isBlank() -> Result.failure(IllegalStateException(text(R.string.settings_view_model_09)))
            else -> previewBackup(content)
        }
    }

    /** Writes [json] to a document created with the system picker (on the IO dispatcher). */
    suspend fun writeBackupFile(uri: Uri, json: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } != null
        }.getOrDefault(false)
    }

    data class ImportResult(val tasks: Int, val notes: Int)

    /**
     * Imports tasks and, for v4 backups, notes. Replacing only replaces notes when the file has
     * a notes section: an older, task-only backup must not wipe the notes on this device.
     */
    suspend fun importTasksFromJson(jsonString: String, replaceExisting: Boolean): Result<ImportResult> = try {
        val backup = TaskBackupManager.parseBackup(jsonString)
        if (backup.tasks.isEmpty() && backup.notes.isEmpty()) {
            Result.failure(IllegalArgumentException(text(R.string.settings_view_model_10)))
        } else {
            val tasks = repository.importTasks(backup.tasks, replaceExisting)
            val notes = if (backup.hasNotesSection) repository.importNotes(backup.notes, replaceExisting) else 0
            Result.success(ImportResult(tasks, notes))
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
