package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles task actions from the home-screen widget and from reminder notifications.
 *
 * This receiver is NOT exported: only PendingIntents created by GMTask can reach it. The
 * previous implementation handled these actions in the exported widget provider, which let any
 * installed app toggle arbitrary tasks by broadcasting a task id.
 *
 * All changes go through [com.example.data.TaskRepository], so they are synced, recurring
 * series advance and reminders are updated exactly as when the user acts in the app.
 */
class TaskActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = AppContainer.from(context)
                when (action) {
                    ACTION_TOGGLE -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                        container.database.taskDao().getTaskById(taskId)?.let {
                            container.taskRepository.setTaskCompleted(it, !it.isCompleted)
                        }
                    }
                    ACTION_COMPLETE -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                        container.database.taskDao().getTaskById(taskId)?.let {
                            if (!it.isCompleted) container.taskRepository.setTaskCompleted(it, true)
                        }
                        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
                        NotificationManagerCompat.from(context).cancel(notificationId)
                    }
                    ACTION_REFRESH -> Unit
                }
                TodayHighPriorityWidgetProvider.updateAllWidgets(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.example.action.TOGGLE_TASK"
        const val ACTION_COMPLETE = "com.example.action.COMPLETE_TASK"
        const val ACTION_REFRESH = "com.example.action.REFRESH_WIDGET"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        fun completeIntent(context: Context, taskId: Long, notificationId: Int) =
            Intent(context, TaskActionReceiver::class.java).apply {
                action = ACTION_COMPLETE
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
    }
}
