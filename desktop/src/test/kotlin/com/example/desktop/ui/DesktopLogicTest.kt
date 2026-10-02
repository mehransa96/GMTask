package com.example.desktop.ui

import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.desktop.Reminders
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class DesktopLogicTest {
    private val today = JalaliDate(1405, 7, 8)
    private fun t(title: String, date: String, done: Boolean = false, time: String? = null, p: TaskPriority = TaskPriority.MEDIUM, cat: String = "کاری", alarm: Boolean = false) =
        TaskEntity(title = title, dueDateJalali = date, isCompleted = done, dueTime = time, priority = p, category = cat, hasAlarm = alarm, completedTimestamp = if (done) 1L else null)

    private val tasks = listOf(
        t("overdue", "1405/07/05"),
        t("today late", "1405/07/08", time = "18:00"),
        t("today early urgent", "1405/07/08", time = "09:00", p = TaskPriority.URGENT),
        t("today untimed", "1405/07/08"),
        t("in five days", "1405/07/13", cat = "شخصی"),
        t("next month", "1405/08/20"),
        t("done", "1405/07/08", done = true)
    )

    @Test
    fun smartListsSelectTheRightTasks() {
        fun titles(f: TaskFilter) = TaskFilters.select(tasks, f, null, "", today).map { it.title }
        assertEquals(listOf("overdue", "today early urgent", "today late", "today untimed"), titles(TaskFilter.TODAY))
        assertEquals(listOf("today early urgent", "today late", "today untimed", "in five days"), titles(TaskFilter.UPCOMING))
        assertEquals(listOf("overdue"), titles(TaskFilter.OVERDUE))
        assertEquals(6, titles(TaskFilter.ALL).size)
        assertEquals(listOf("done"), titles(TaskFilter.COMPLETED))
    }

    @Test
    fun categoryAndPersianSearchNarrowTheList() {
        assertEquals(listOf("in five days"), TaskFilters.select(tasks, TaskFilter.ALL, "شخصی", "", today).map { it.title })
        assertEquals(listOf("next month"), TaskFilters.select(tasks, TaskFilter.ALL, null, "NEXT", today).map { it.title })
    }

    @Test
    fun groupsFollowListOrder() {
        val groups = TaskFilters.groupByDate(TaskFilters.select(tasks, TaskFilter.TODAY, null, "", today))
        assertEquals(listOf("1405/07/05", "1405/07/08"), groups.map { it.first })
        assertEquals(3, groups[1].second.size)
    }

    @Test
    fun weekReportCountsTheLastSevenDays() {
        // The desktop screen uses the shared PeriodReport; same data, same figures as before.
        val r = com.example.util.PeriodReport.build(tasks, today, 7)
        assertEquals(5, r.planned) // overdue (07/05) + three today + done today
        assertEquals(1, r.completed)
        assertEquals(20, r.rate)
        assertEquals(1, r.overdue)
        assertEquals(7, r.days.size)
        assertEquals(today, r.days.last().date)
        assertEquals(4, r.days.last().total)
    }

    @Test
    fun remindersFireInTheirWindowOnlyForOpenTimedTasksToday() {
        val list = listOf(
            t("due now", "1405/07/08", time = "10:00", alarm = true),
            t("no alarm", "1405/07/08", time = "10:00"),
            t("later", "1405/07/08", time = "10:30", alarm = true),
            t("done", "1405/07/08", time = "10:00", alarm = true, done = true),
            t("tomorrow", "1405/07/09", time = "10:00", alarm = true),
            t("long ago", "1405/07/08", time = "08:00", alarm = true)
        )
        assertEquals(listOf("due now"), Reminders.due(list, today, LocalTime.of(10, 1)).map { it.title })
        assertEquals(emptyList<String>(), Reminders.due(list, today, LocalTime.of(9, 59)).map { it.title })
    }

    @Test
    fun sharedHexColourParserMatchesAndroidFormats() {
        assertEquals(0xFF3B82F6L, com.example.data.TaskCategories.parseHexColor("#3B82F6"))
        assertEquals(0x803B82F6L, com.example.data.TaskCategories.parseHexColor("803B82F6"))
        assertEquals(null, com.example.data.TaskCategories.parseHexColor("#12345"))
        assertEquals(null, com.example.data.TaskCategories.parseHexColor("blue"))
        assertEquals(null, com.example.data.TaskCategories.parseHexColor(null))
    }

    @Test
    fun customCategoriesFromThePhoneAreListedAfterTheBuiltInOnes() {
        val names = TaskFilters.categoryNames(tasks + t("gym", "1405/07/08", cat = "باشگاه") + t("gym2", "1405/07/09", cat = "باشگاه "))
        assertEquals(com.example.data.TaskCategories.ALL_CATEGORIES.map { it.titleFa } + "باشگاه", names)
    }

    @Test
    fun onlyOneRunningCopyPerDataFolder() {
        val dir = java.nio.file.Files.createTempDirectory("gmtask-lock").toFile()
        // Another process holding the lock (simulated with a second channel in this JVM).
        val other = java.io.RandomAccessFile(java.io.File(dir, "gmtask.lock"), "rw").channel
        val held = other.lock()
        assertEquals(false, com.example.desktop.SingleInstance.acquire(dir))
        held.release(); other.close()
        assertEquals(true, com.example.desktop.SingleInstance.acquire(dir))
        com.example.desktop.SingleInstance.release()
        dir.deleteRecursively()
    }

    @Test
    fun tagFilterAndTagSearch() {
        val tagged = tasks + t("tagged", "1405/07/08").copy(tags = "پروژه آلفا, فوری")
        assertEquals(listOf("tagged"), TaskFilters.select(tagged, TaskFilter.ALL, null, "", today, tag = "#فوری").map { it.title })
        assertEquals(listOf("tagged"), TaskFilters.select(tagged, TaskFilter.ALL, null, "آلفا", today).map { it.title })
    }
}
