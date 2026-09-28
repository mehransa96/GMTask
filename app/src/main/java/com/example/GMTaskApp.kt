package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

/**
 * Custom Application class for GMTask.
 * Created by Mehran Sabzali - GMTask
 */
class GMTaskApp : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
        } catch (e: Throwable) {
            android.util.Log.e("GMTaskApp", "FirebaseApp init warning", e)
        }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_REMINDERS,
                "یادآورهای وظایف GMTask",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان‌های مربوط به زمان سررسید و یادآور وظایف"
                enableVibration(true)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_REMINDERS = "taskyar_reminders"
    }
}
