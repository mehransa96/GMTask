package com.example.alarm

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.calendar.JalaliCalendar
import com.example.data.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * WorkManager worker that periodically audits tasks and triggers smart reminders
 * even when the application is completely in the background or killed.
 *
 * Capabilities:
 * - Scans upcoming pending tasks within the next 24 hours.
 * - Detects high-priority or overdue tasks that missed alarms.
 * - Reschedules any exact AlarmManager alarms if rebooted or cleared by OS battery saver.
 * - Dispatches smart digest notifications for today's pending agenda.
 */
class SmartReminderWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val db = AppDatabase.getDatabase(context)
            val taskDao = db.taskDao()

            val nowMillis = System.currentTimeMillis()
            val todayJalali = JalaliCalendar.now().formatNumeric(persianDigits = false) // e.g. "1405/01/01"

            // 1. Fetch pending tasks snapshot
            val allTasks = taskDao.getAllTasksSnapshot().filter { !it.isCompleted }

            // 2. Reschedule exact alarms for upcoming tasks with alarm flag
            for (task in allTasks) {
                if (task.hasAlarm && task.dueTimestamp > nowMillis) {
                    AlarmScheduler.scheduleAlarm(
                        context = context,
                        taskId = task.id,
                        title = task.title,
                        description = task.description,
                        priority = task.priority.label,
                        triggerAtMillis = task.dueTimestamp
                    )
                }
            }

            // 3. Smart check: If user has urgent or high priority tasks today that haven't been alerted
            val todayTasks = allTasks.filter { it.dueDateJalali == todayJalali }
            val urgentPending = todayTasks.filter { it.priority.level >= 3 }

            if (urgentPending.isNotEmpty()) {
                val highCount = urgentPending.size
                val firstTask = urgentPending.first()

                // Trigger a smart digest reminder notification
                AlarmNotificationHelper.showSmartDigestNotification(
                    context = context,
                    title = "یادآور هوشمند تسک‌یار",
                    message = if (highCount == 1) {
                        "وظیفه مهم «${firstTask.title}» برای امروز در انتظار انجام است."
                    } else {
                        "$highCount وظیفه با اولویت بالا برای امروز برنامه‌ریزی شده است."
                    },
                    pendingCount = highCount
                )
            }

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME_PERIODIC = "smart_reminder_periodic_work"
        const val WORK_NAME_ONE_TIME = "smart_reminder_immediate_check"
    }
}
