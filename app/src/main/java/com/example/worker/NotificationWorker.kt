package com.example.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.AppContainer
import com.example.GMTaskApp
import com.example.MainActivity
import com.example.R
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.widget.TaskActionReceiver

/**
 * Shows a task reminder. The task is re-read from the database at fire time, so a reminder for
 * a task that was completed, deleted or rescheduled in the meantime is never shown.
 */
class NotificationWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val syncId = inputData.getString(KEY_SYNC_ID) ?: return Result.success()
        val task = AppContainer.from(applicationContext).database.taskDao().getTaskBySyncId(syncId)
            ?: return Result.success()
        if (task.isCompleted || !task.hasAlarm) return Result.success()
        if (!canPostNotifications()) return Result.success()

        val notificationId = syncId.hashCode()
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TASK_ID, task.id)
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext, notificationId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val doneIntent = PendingIntent.getBroadcast(
            applicationContext, notificationId,
            TaskActionReceiver.completeIntent(applicationContext, task.id, notificationId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val date = JalaliDate.parse(task.dueDateJalali)
        val whenText = buildString {
            if (date != null) append("${date.day} ${date.getMonthName()}")
            task.dueTime?.takeIf { it.isNotBlank() }?.let { append(" "); append(applicationContext.getString(R.string.notification_reminder_at_time, it)) }
        }
        val body = PersianText.toPersianDigits(whenText.ifBlank { applicationContext.getString(R.string.notification_reminder_due_now) })

        // Lock screen shows only a generic line; the task title stays private.
        val publicVersion = NotificationCompat.Builder(applicationContext, GMTaskApp.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_widget_check)
            .setContentTitle(applicationContext.getString(R.string.notification_public_title))
            .setContentText(applicationContext.getString(R.string.notification_public_text))
            .build()

        val notification = NotificationCompat.Builder(applicationContext, GMTaskApp.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_widget_check)
            .setContentTitle(task.title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(R.drawable.ic_widget_check, applicationContext.getString(R.string.notification_action_done), doneIntent)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call; nothing else to do.
        }
        return Result.success()
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
    }

    companion object {
        const val KEY_SYNC_ID = "task_sync_id"
        const val EXTRA_OPEN_TASK_ID = "open_task_id"
    }
}
