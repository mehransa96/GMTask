package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

import com.example.sync.FirestoreSyncWorker
import com.example.ui.settings.AppSettings

/**
 * BroadcastReceiver listening for device boot completion or timezone/time changes.
 * Automatically triggers background WorkManager to reschedule all pending alarms and audits.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d("BootCompletedReceiver", "Received broadcast: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            // Re-establish periodic background work and immediate check
            AlarmScheduler.setupSmartRemindersWorkManager(context)
            AlarmScheduler.triggerImmediateSmartCheck(context)

            val settings = AppSettings(context)
            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncWorker.setupPeriodicSync(context)
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }
}
