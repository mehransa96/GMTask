package com.example.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.AppContainer
import com.example.widget.TodayHighPriorityWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reminder delays are computed for the current time zone. When the zone or wall clock changes
 * (travel, manual change, DST rule updates) every pending reminder is recomputed. Boot is not
 * needed here because WorkManager persists its jobs across reboots, but it is handled too so
 * the widget shows the right "today" after a restart.
 */
class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED -> Unit
            else -> return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                resync(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Recomputes every pending reminder for the current zone/clock and refreshes the widget. */
        suspend fun resync(context: Context) {
            val container = AppContainer.from(context)
            val tasks = container.database.taskDao().getPendingTasksWithAlarm()
            container.reminderScheduler.sync(tasks)
            TodayHighPriorityWidgetProvider.updateAllWidgets(context)
        }
    }
}
