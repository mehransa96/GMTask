package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.widget.TaskWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "taskyar_reminders_channel"
        const val ACTION_COMPLETE = "com.example.ACTION_COMPLETE"
        const val ACTION_SNOOZE = "com.example.ACTION_SNOOZE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(AlarmScheduler.EXTRA_TASK_ID, -1L)
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TASK_TITLE) ?: "یادآور وظیفه"
        val desc = intent.getStringExtra(AlarmScheduler.EXTRA_TASK_DESC) ?: ""
        val priority = intent.getStringExtra(AlarmScheduler.EXTRA_TASK_PRIORITY) ?: "متوسط"

        when (intent.action) {
            ACTION_COMPLETE -> {
                if (taskId != -1L) {
                    CoroutineScope(Dispatchers.IO).launch {
                        val db = AppDatabase.getDatabase(context)
                        val task = db.taskDao().getTaskById(taskId)
                        if (task != null) {
                            db.taskDao().updateTask(
                                task.copy(
                                    isCompleted = true,
                                    completedAtTimestamp = System.currentTimeMillis()
                                )
                            )
                        }
                        TaskWidgetProvider.updateWidget(context)
                    }
                }
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(taskId.toInt())
            }
            ACTION_SNOOZE -> {
                if (taskId != -1L) {
                    val snoozeTime = System.currentTimeMillis() + 10 * 60 * 1000L
                    AlarmScheduler.scheduleAlarm(context, taskId, title, desc, priority, snoozeTime)
                }
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(taskId.toInt())
            }
            else -> {
                showNotification(context, taskId, title, desc, priority)
                TaskWidgetProvider.updateWidget(context)
            }
        }
    }

    private fun showNotification(
        context: Context,
        taskId: Long,
        title: String,
        desc: String,
        priority: String
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "یادآورهای تسک‌یار",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان‌ها و آلارم‌های زمان‌بندی شده برای وظایف"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Tap opens AlarmDismissActivity
        val contentIntent = Intent(context, AlarmDismissActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmScheduler.EXTRA_TASK_ID, taskId)
            putExtra(AlarmScheduler.EXTRA_TASK_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_TASK_DESC, desc)
            putExtra(AlarmScheduler.EXTRA_TASK_PRIORITY, priority)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action: Complete
        val completeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_COMPLETE
            putExtra(AlarmScheduler.EXTRA_TASK_ID, taskId)
        }
        val completePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId + 100000).toInt(),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action: Snooze
        val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(AlarmScheduler.EXTRA_TASK_ID, taskId)
            putExtra(AlarmScheduler.EXTRA_TASK_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_TASK_DESC, desc)
            putExtra(AlarmScheduler.EXTRA_TASK_PRIORITY, priority)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId + 200000).toInt(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("⏰ $title")
            .setContentText(if (desc.isNotBlank()) desc else "زمان رسیدگی به وظیفه با اولویت $priority")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .setContentIntent(contentPendingIntent)
            .addAction(android.R.drawable.checkbox_on_background, "انجام شد ✓", completePendingIntent)
            .addAction(android.R.drawable.ic_menu_recent_history, "۱۰ دقیقه تعویق", snoozePendingIntent)
            .build()

        notificationManager.notify(taskId.toInt(), notification)
    }
}
