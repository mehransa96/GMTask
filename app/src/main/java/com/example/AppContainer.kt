package com.example

import android.content.Context
import com.example.data.AiSettingsRepository
import com.example.data.AppDatabase
import com.example.data.LocalAccountDataCleaner
import com.example.data.TaskChangeEffects
import com.example.data.TaskEntity
import com.example.data.TaskRepository
import com.example.data.UserPreferencesRepository
import com.example.security.AppLockController
import com.example.util.TodayClock
import com.example.sync.FirebaseSyncManager
import com.example.sync.SyncLocalChangeListener
import com.example.sync.SyncScheduler
import com.example.widget.TodayHighPriorityWidgetProvider
import com.example.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Application-scoped object graph (manual dependency injection).
 *
 * The project previously declared Hilt modules that were never wired (no @HiltAndroidApp, no
 * Hilt plugin), while every ViewModel, worker and receiver built its own DAO/repository
 * instances. That meant several independent write paths, some of which skipped sync. This
 * container is the single place that builds the graph, so every entry point shares the same
 * repository and side effects.
 */
class AppContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    /** Lives as long as the process; for app-wide state that must outlive any screen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase = AppDatabase.getDatabase(appContext)
    val preferences = UserPreferencesRepository(appContext)
    val todayClock = TodayClock(appScope)
    val appLock = AppLockController(preferences, appScope)
    val reminderScheduler = ReminderScheduler(appContext)
    val syncScheduler = SyncScheduler(appContext)
    val aiSettingsRepository = AiSettingsRepository(appContext)

    val syncManager: FirebaseSyncManager = FirebaseSyncManager.getInstance(
        context = appContext,
        db = database,
        scheduler = syncScheduler,
        listener = object : SyncLocalChangeListener {
            override fun onRemoteTasksApplied(saved: List<TaskEntity>, deleted: List<TaskEntity>) {
                reminderScheduler.sync(saved)
                reminderScheduler.cancelAll(deleted)
                refreshWidgets()
            }
        }
    )

    val taskRepository = TaskRepository(
        db = database,
        effects = object : TaskChangeEffects {
            override fun onTasksSaved(tasks: List<TaskEntity>) = reminderScheduler.sync(tasks)
            override fun onTasksDeleted(tasks: List<TaskEntity>) = reminderScheduler.cancelAll(tasks)
            override fun onDataChanged() {
                syncManager.requestSync()
                refreshWidgets()
            }
        }
    )

    val localDataCleaner = LocalAccountDataCleaner(
        db = database,
        preferences = preferences,
        sync = syncManager,
        cancelReminders = reminderScheduler::cancelAll,
        onDataCleared = ::refreshWidgets
    )

    private fun refreshWidgets() {
        // Widget failures must never break data operations.
        runCatching { TodayHighPriorityWidgetProvider.updateAllWidgets(appContext) }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun from(context: Context): AppContainer = INSTANCE ?: synchronized(this) {
            INSTANCE ?: AppContainer(context.applicationContext).also { INSTANCE = it }
        }
    }
}
