package com.example

import com.example.util.SessionDiagnostics
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Application entry point: initialises Firebase (optional), notification channels and the
 * background sync schedule.
 */
class GMTaskApp : Application() {

    val container: AppContainer by lazy { AppContainer.from(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val diagnostics = SessionDiagnostics.current
        diagnostics.record(SessionDiagnostics.Event.START)
        try {
            // Returns null (no exception) when google-services.json is absent; the app then
            // runs fully offline and cloud features report themselves as unavailable.
            if (com.google.firebase.FirebaseApp.initializeApp(this) == null) {
                diagnostics.record(SessionDiagnostics.Event.CLOUD_UNCONFIGURED)
            }
        } catch (e: Exception) {
            diagnostics.record(SessionDiagnostics.Event.CLOUD_INIT_FAILED)
            Log.w(TAG, "Firebase initialisation skipped: ${e.javaClass.simpleName}")
        }
        createNotificationChannels()
        com.example.ai.GeminiAiAssistant.defaultConfigProvider = {
            container.aiSettingsRepository.aiConfigFlow.first()
        }
        container.syncManager.start()
        container.syncScheduler.schedulePeriodicSync()
        // Digit style for everything outside the UI too (notifications, widgets).
        appScope.launch {
            container.preferences.persianDigits.collect { com.example.calendar.PersianText.usePersianDigits = it }
        }
        appScope.launch {
            runCatching { container.aiSettingsRepository.migrateLegacyPlaintextKeys() }
                .onFailure {
                    diagnostics.record(SessionDiagnostics.Event.KEY_MIGRATION_DEFERRED)
                    Log.w(TAG, "API key migration deferred: ${it.javaClass.simpleName}")
                }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_REMINDERS,
                getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_reminders_description)
                enableVibration(true)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "GMTaskApp"
        const val CHANNEL_REMINDERS = "taskyar_reminders"
    }
}
