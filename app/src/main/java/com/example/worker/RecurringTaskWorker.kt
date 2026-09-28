package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.TaskRecurrence
import com.example.util.RecurringTaskHelper
import com.example.widget.TodayHighPriorityWidgetProvider

class RecurringTaskWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong("task_id", -1L)
        if (taskId == -1L) return Result.failure()

        val db = AppDatabase.getDatabase(context)
        val parentTask = db.taskDao().getTaskById(taskId) ?: return Result.failure()

        if (parentTask.recurrence == TaskRecurrence.NONE) return Result.success()

        val nextTask = RecurringTaskHelper.createNextOccurrence(parentTask) ?: return Result.success()

        // Check if an occurrence already exists on that date for this series
        val rootParentId = parentTask.parentRecurringTaskId ?: parentTask.id
        val existing = db.taskDao().findOccurrenceByDate(rootParentId, nextTask.dueDateJalali)
        if (existing == null) {
            db.taskDao().insertTask(nextTask)
            TodayHighPriorityWidgetProvider.updateAllWidgets(context)
        }

        return Result.success()
    }
}
