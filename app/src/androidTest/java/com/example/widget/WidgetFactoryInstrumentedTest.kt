package com.example.widget

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.AppContainer
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The widget list reads the database directly on each refresh; this checks it reflects creates,
 * priority changes and deletions, and shows nothing after a sign-out wipe (no stale private data).
 */
@RunWith(AndroidJUnit4::class)
class WidgetFactoryInstrumentedTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = AppContainer.from(context)
    private val repo = container.taskRepository

    private fun factory() = TodayHighPriorityRemoteViewsFactory(context).apply { onCreate() }

    private fun ids(f: TodayHighPriorityRemoteViewsFactory): List<Long> = (0 until f.count).map { f.getItemId(it) }

    @Test
    fun reflectsTodaysImportantTasksAndForgetsThemAfterSignOutWipe() {
        val today = JalaliCalendar.now().formatNumeric(false)
        val id = runBlocking {
            repo.insertTask(TaskEntity(title = "ویجت آزمون", dueDateJalali = today, priority = TaskPriority.URGENT))
        }
        val f = factory()
        assertTrue(id in ids(f))
        assertNotNull(f.getViewAt(ids(f).indexOf(id)))

        // Lowered to MEDIUM: no longer an important task for the widget.
        runBlocking { repo.updateTask(repo.getTaskById(id)!!.copy(priority = TaskPriority.MEDIUM)) }
        f.onDataSetChanged()
        assertFalse(id in ids(f))

        runBlocking { repo.updateTask(repo.getTaskById(id)!!.copy(priority = TaskPriority.HIGH)) }
        f.onDataSetChanged()
        assertTrue(id in ids(f))

        // Sign-out wipe: the widget must not keep showing the previous account's tasks.
        runBlocking { container.localDataCleaner.clear() }
        f.onDataSetChanged()
        assertEquals(0, f.count)
        f.onDestroy()
    }
}
