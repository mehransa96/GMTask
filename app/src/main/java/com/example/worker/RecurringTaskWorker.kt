package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.AppDatabase
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence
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

        val currentDate = JalaliDate.parse(parentTask.dueDateJalali) ?: JalaliCalendar.now()
        val nextDate = when (parentTask.recurrence) {
            TaskRecurrence.DAILY -> currentDate.plusDays(1)
            TaskRecurrence.WEEKLY -> currentDate.plusDays(7)
            TaskRecurrence.MONTHLY -> {
                var m = currentDate.month + 1
                var y = currentDate.year
                if (m > 12) {
                    m = 1
                    y += 1
                }
                val maxDays = JalaliCalendar.getDaysInMonth(y, m)
                val d = if (currentDate.day > maxDays) maxDays else currentDate.day
                JalaliDate(y, m, d)
            }
            TaskRecurrence.NONE -> currentDate
        }

        val nextDateStr = nextDate.formatNumeric(persianDigits = false)

        val newTask = TaskEntity(
            title = parentTask.title,
            description = parentTask.description,
            category = parentTask.category,
            priority = parentTask.priority,
            dueDateJalali = nextDateStr,
            dueTime = parentTask.dueTime,
            isCompleted = false,
            hasAlarm = parentTask.hasAlarm,
            recurrence = parentTask.recurrence,
            parentRecurringTaskId = if (parentTask.parentRecurringTaskId != null) parentTask.parentRecurringTaskId else parentTask.id
        )

        db.taskDao().insertTask(newTask)
        TodayHighPriorityWidgetProvider.updateAllWidgets(context)

        return Result.success()
    }
}
