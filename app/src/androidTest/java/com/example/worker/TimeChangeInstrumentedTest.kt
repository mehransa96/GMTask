package com.example.worker

import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.AppContainer
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.TimeZone
import kotlin.math.abs

/**
 * Time-zone / clock changes and reboots on a device: the receiver is registered for every
 * relevant broadcast, a zone change moves pending reminders to the same wall-clock time in the
 * new zone, and a reminder job that went missing is scheduled again.
 * (System broadcasts are protected, so the test calls the receiver's work directly.)
 */
@RunWith(AndroidJUnit4::class)
class TimeChangeInstrumentedTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo = AppContainer.from(context).taskRepository
    private val workManager = WorkManager.getInstance(context)
    private val originalZone: TimeZone = TimeZone.getDefault()

    @After
    fun restoreZone() {
        TimeZone.setDefault(originalZone)
    }

    private fun insert(task: TaskEntity): TaskEntity = runBlocking {
        val id = repo.insertTask(task)
        repo.getTaskById(id)!!
    }

    private fun info(task: TaskEntity): WorkInfo? = runBlocking {
        workManager.getWorkInfosForUniqueWorkFlow(ReminderScheduler.workName(task.syncId)).first()
            .firstOrNull { it.state == WorkInfo.State.ENQUEUED }
    }

    /** Waits (bounded) until the enqueued job satisfies [ok]; enqueueing is asynchronous. */
    private fun awaitInfo(task: TaskEntity, ok: (WorkInfo?) -> Boolean): WorkInfo? {
        val deadline = System.currentTimeMillis() + 10_000
        var current = info(task)
        while (!ok(current) && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
            current = info(task)
        }
        return current
    }

    private fun inTwoDays() = JalaliCalendar.now().plusDays(2).formatNumeric(false)

    @Test
    fun receiverIsRegisteredForClockZoneDateAndBoot() {
        val actions = listOf(
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_BOOT_COMPLETED
        )
        for (action in actions) {
            val receivers = context.packageManager.queryBroadcastReceivers(Intent(action).setPackage(context.packageName), 0)
            assertTrue(
                "no receiver for $action",
                receivers.any { it.activityInfo.name == TimeChangeReceiver::class.java.name }
            )
        }
    }

    @Test
    fun zoneChangeKeepsTheWallClockTime() {
        // Asia/Tehran is UTC+03:30 all year (no DST since 2022), so the shift to UTC is exact.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
        val task = insert(TaskEntity(title = "یادآور منطقه زمانی", dueDateJalali = inTwoDays(), dueTime = "10:00", hasAlarm = true))
        val before = awaitInfo(task) { it != null }!!.nextScheduleTimeMillis

        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        runBlocking { TimeChangeReceiver.resync(context) }
        val after = awaitInfo(task) { it != null && it.nextScheduleTimeMillis != before }!!.nextScheduleTimeMillis

        // 10:00 in UTC is 3.5 hours after 10:00 in Tehran; allow for enqueue latency.
        val shift = after - before
        assertTrue("shift was $shift ms", abs(shift - 12_600_000L) < 5_000L)
        assertEquals(
            ReminderTime.triggerAtMillis(task)!!.toDouble(), after.toDouble(), 5_000.0
        )
    }

    @Test
    fun lostReminderJobIsScheduledAgain() {
        val task = insert(TaskEntity(title = "یادآور گم‌شده", dueDateJalali = inTwoDays(), dueTime = "11:00", hasAlarm = true))
        assertTrue(awaitInfo(task) { it != null } != null)

        workManager.cancelUniqueWork(ReminderScheduler.workName(task.syncId))
        assertEquals(null, awaitInfo(task) { it == null })

        runBlocking { TimeChangeReceiver.resync(context) }
        assertTrue("reminder not restored", awaitInfo(task) { it != null } != null)
    }
}
