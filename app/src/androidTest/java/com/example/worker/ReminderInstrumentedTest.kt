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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private fun states(task: TaskEntity): List<WorkInfo.State> = runBlocking {
        workManager.getWorkInfosForUniqueWorkFlow(ReminderScheduler.workName(task.syncId)).first().map { it.state }
    }

    /** Enqueue/cancel are asynchronous; wait (bounded) for the scheduler's effect to land. */
    private fun awaitPending(task: TaskEntity, pending: Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while ((WorkInfo.State.ENQUEUED in states(task)) != pending && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
        }
        assertEquals("reminder pending for ${task.title}", pending, WorkInfo.State.ENQUEUED in states(task))
    }

    @Test
    fun repositoryWritesScheduleReplaceAndCancelTheReminder() {
        val task = insert(TaskEntity(title = "یادآور آزمون", dueDateJalali = tomorrow(), dueTime = "10:00", hasAlarm = true))
        awaitPending(task, true)
        assertEquals(listOf(WorkInfo.State.ENQUEUED), states(task))

        // Completing cancels; reopening schedules again.
        runBlocking { repo.setTaskCompleted(task, true) }
        awaitPending(task, false)
        val reopened = runBlocking { repo.getTaskById(task.id)!! }
        runBlocking { repo.setTaskCompleted(reopened, false) }
        awaitPending(task, true)

        // Turning the alarm off cancels; deleting leaves nothing pending.
        val current = runBlocking { repo.getTaskById(task.id)!! }
        runBlocking { repo.updateTask(current.copy(hasAlarm = false)) }
        awaitPending(task, false)
        runBlocking { repo.updateTask(current.copy(hasAlarm = true)) }
        awaitPending(task, true)
        runBlocking { repo.deleteTask(repo.getTaskById(task.id)!!) }
        awaitPending(task, false)
    }

    @Test
    fun pastReminderIsNotScheduled() {
        val yesterday = JalaliCalendar.now().plusDays(-1).formatNumeric(false)
        val task = insert(TaskEntity(title = "گذشته", dueDateJalali = yesterday, dueTime = "10:00", hasAlarm = true))
        awaitPending(task, false)
        runBlocking { repo.deleteTask(task) }
    }

    @Test
    fun workerNotifiesOnlyForATaskThatStillWantsIt() {
        val nm = context.getSystemService(NotificationManager::class.java)
        val task = insert(TaskEntity(title = "اعلان آزمون", dueDateJalali = tomorrow(), dueTime = "09:30", hasAlarm = true))
        val notificationId = task.syncId.hashCode()
        fun posted() = nm.activeNotifications.any { it.id == notificationId }

        // notify()/cancel() are applied asynchronously by the system server, so the posted
        // state is awaited (bounded) instead of read immediately.
        fun awaitPosted(expected: Boolean) {
            val deadline = System.currentTimeMillis() + 5_000
            while (posted() != expected && System.currentTimeMillis() < deadline) Thread.sleep(50)
            assertEquals("notification posted", expected, posted())
        }
        // "Stays silent" must hold for a while, not just at one instant, to catch a late post.
        fun assertStaysUnposted() {
            val until = System.currentTimeMillis() + 1_500
            while (System.currentTimeMillis() < until) {
                assertFalse("worker posted a notification it should not have", posted())
                Thread.sleep(50)
            }
        }

        fun runWorker(): ListenableWorker.Result = runBlocking {
            TestListenableWorkerBuilder<NotificationWorker>(context)
                .setInputData(workDataOf(NotificationWorker.KEY_SYNC_ID to task.syncId))
                .build()
                .doWork()
        }

        assertEquals(ListenableWorker.Result.success(), runWorker())
        awaitPosted(true)
        nm.cancel(notificationId)
        awaitPosted(false)

        // Completed or deleted in the meantime: the worker re-reads the task and stays silent.
        runBlocking { repo.setTaskCompleted(task, true) }
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertStaysUnposted()
        runBlocking { repo.deleteTask(repo.getTaskById(task.id)!!) }
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertStaysUnposted()
    }
}
