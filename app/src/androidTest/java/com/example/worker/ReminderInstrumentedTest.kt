package com.example.worker

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.example.AppContainer
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Reminders end to end on a device: the repository's side effects schedule, replace and cancel the
 * real WorkManager job, and the worker posts a notification only for a task that still wants one.
 */
@RunWith(AndroidJUnit4::class)
class ReminderInstrumentedTest {

    @get:Rule
    val permissions: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        else GrantPermissionRule.grant()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = AppContainer.from(context)
    private val repo = container.taskRepository
    private val workManager = WorkManager.getInstance(context)

    private fun tomorrow() = JalaliCalendar.now().plusDays(1).formatNumeric(false)

    private fun insert(task: TaskEntity): TaskEntity = runBlocking {
        val id = repo.insertTask(task)
        repo.getTaskById(id)!!
    }

    private fun states(task: TaskEntity): List<WorkInfo.State> =
        workManager.getWorkInfosForUniqueWork(ReminderScheduler.workName(task.syncId)).get().map { it.state }

    @Test
    fun repositoryWritesScheduleReplaceAndCancelTheReminder() {
        val task = insert(TaskEntity(title = "یادآور آزمون", dueDateJalali = tomorrow(), dueTime = "10:00", hasAlarm = true))
        assertEquals(listOf(WorkInfo.State.ENQUEUED), states(task))

        // Completing cancels; reopening schedules again.
        runBlocking { repo.setTaskCompleted(task, true) }
        assertFalse(WorkInfo.State.ENQUEUED in states(task))
        val reopened = runBlocking { repo.getTaskById(task.id)!! }
        runBlocking { repo.setTaskCompleted(reopened, false) }
        assertTrue(WorkInfo.State.ENQUEUED in states(task))

        // Turning the alarm off cancels; deleting leaves nothing pending.
        val current = runBlocking { repo.getTaskById(task.id)!! }
        runBlocking { repo.updateTask(current.copy(hasAlarm = false)) }
        assertFalse(WorkInfo.State.ENQUEUED in states(task))
        runBlocking { repo.updateTask(current.copy(hasAlarm = true)) }
        assertTrue(WorkInfo.State.ENQUEUED in states(task))
        runBlocking { repo.deleteTask(repo.getTaskById(task.id)!!) }
        assertFalse(WorkInfo.State.ENQUEUED in states(task))
    }

    @Test
    fun pastReminderIsNotScheduled() {
        val yesterday = JalaliCalendar.now().plusDays(-1).formatNumeric(false)
        val task = insert(TaskEntity(title = "گذشته", dueDateJalali = yesterday, dueTime = "10:00", hasAlarm = true))
        assertFalse(WorkInfo.State.ENQUEUED in states(task))
        runBlocking { repo.deleteTask(task) }
    }

    @Test
    fun workerNotifiesOnlyForATaskThatStillWantsIt() {
        val nm = context.getSystemService(NotificationManager::class.java)
        val task = insert(TaskEntity(title = "اعلان آزمون", dueDateJalali = tomorrow(), dueTime = "09:30", hasAlarm = true))
        val notificationId = task.syncId.hashCode()

        fun runWorker(): ListenableWorker.Result = runBlocking {
            TestListenableWorkerBuilder<NotificationWorker>(context)
                .setInputData(workDataOf(NotificationWorker.KEY_SYNC_ID to task.syncId))
                .build()
                .doWork()
        }

        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertTrue(nm.activeNotifications.any { it.id == notificationId })
        nm.cancel(notificationId)

        // Completed or deleted in the meantime: the worker re-reads the task and stays silent.
        runBlocking { repo.setTaskCompleted(task, true) }
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertFalse(nm.activeNotifications.any { it.id == notificationId })
        runBlocking { repo.deleteTask(repo.getTaskById(task.id)!!) }
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertFalse(nm.activeNotifications.any { it.id == notificationId })
    }
}
