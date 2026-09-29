package com.example.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.TaskEntity
import java.util.concurrent.TimeUnit

/**
 * Schedules one reminder per task (unique work keyed by the task's sync id), replacing any
 * previous schedule when the task changes and cancelling it when the task is completed or
 * deleted. Trigger times come from [ReminderTime], which works in the Jalali calendar and the
 * device time zone.
 */
class ReminderScheduler(context: Context, private val clock: () -> Long = System::currentTimeMillis) {
    private val workManager by lazy { WorkManager.getInstance(context.applicationContext) }

    fun sync(tasks: List<TaskEntity>) = tasks.forEach { schedule(it) }

    fun schedule(task: TaskEntity) {
        val triggerAt = ReminderTime.triggerAtMillis(task)
        val now = clock()
        if (!task.hasAlarm || task.isCompleted || triggerAt == null || triggerAt <= now) {
            cancel(task)
            return
        }
        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(triggerAt - now, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(NotificationWorker.KEY_SYNC_ID to task.syncId))
            .addTag(TAG_REMINDER)
            .build()
        workManager.enqueueUniqueWork(workName(task.syncId), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(task: TaskEntity) {
        workManager.cancelUniqueWork(workName(task.syncId))
    }

    fun cancelAll(tasks: List<TaskEntity>) = tasks.forEach { cancel(it) }

    companion object {
        const val TAG_REMINDER = "gmtask-reminder"
        fun workName(syncId: String) = "reminder-$syncId"
    }
}
