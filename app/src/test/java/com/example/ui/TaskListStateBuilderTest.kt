package com.example.ui

import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskSortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskListStateBuilderTest {
    private val today = "1405/07/07"
    private val tomorrow = "1405/07/08"

    private var nextId = 1L
    private fun task(
        title: String,
        due: String = today,
        done: Boolean = false,
        priority: TaskPriority = TaskPriority.MEDIUM,
        category: String = "کاری",
        time: String? = null
    ) = TaskEntity(id = nextId++, title = title, dueDateJalali = due, isCompleted = done,
        priority = priority, category = category, dueTime = time)

    @Test
    fun splitsTodayAndOtherAndCounts() {
        val tasks = listOf(
            task("a"), task("b", done = true), task("c", due = tomorrow, category = "شخصی")
        )
        val s = TaskListStateBuilder.build(tasks, today, TaskListQuery())
        assertEquals(listOf("a", "b"), s.todaySection.map { it.title })
        assertEquals(listOf("c"), s.otherSection.map { it.title })
        assertEquals(1, s.todayCompletedCount)
        assertEquals(2, s.todayTotalCount)
        assertEquals(mapOf(TaskStatusFilter.ALL to 3, TaskStatusFilter.PENDING to 2, TaskStatusFilter.COMPLETED to 1), s.statusCounts)
        assertEquals(2, s.todayCategoryCounts[TaskListQuery.ALL_CATEGORIES])
        assertEquals(2, s.todayCategoryCounts["کاری"])
        assertEquals(null, s.todayCategoryCounts["شخصی"]) // only today's tasks are counted
    }

    @Test
    fun searchUsesPersianNormalization() {
        val tasks = listOf(task("كتاب خواندن"), task("خرید"))
        val s = TaskListStateBuilder.build(tasks, today, TaskListQuery(search = "کتاب"))
        assertEquals(listOf("كتاب خواندن"), s.filteredTasks.map { it.title })
    }

    @Test
    fun categoryAndStatusFilters() {
        val tasks = listOf(task("a", category = "شخصی"), task("b", category = "شخصی", done = true), task("c"))
        val s = TaskListStateBuilder.build(tasks, today, TaskListQuery(category = "شخصی", status = TaskStatusFilter.PENDING))
        assertEquals(listOf("a"), s.filteredTasks.map { it.title })
        // Status chip counts are always over all tasks, independent of the active filters.
        assertEquals(3, s.statusCounts[TaskStatusFilter.ALL])
    }

    @Test
    fun focusModeShowsOnlyTodaysHighPriority() {
        val tasks = listOf(
            task("urgent", priority = TaskPriority.URGENT),
            task("high-done", priority = TaskPriority.HIGH, done = true),
            task("low"),
            task("high-tomorrow", due = tomorrow, priority = TaskPriority.HIGH)
        )
        val s = TaskListStateBuilder.build(tasks, today, TaskListQuery(focusMode = true, search = "ignored in focus"))
        assertEquals(listOf("urgent", "high-done"), s.todaySection.map { it.title })
        assertTrue(s.otherSection.isEmpty())
        assertEquals(2, s.focusTotalCount)
        assertEquals(1, s.focusCompletedCount)
    }

    @Test
    fun pagingLimitsVisibleItems() {
        val tasks = (1..25).map { task("t$it", due = tomorrow) }
        val s = TaskListStateBuilder.build(tasks, today, TaskListQuery(visibleLimit = 20))
        assertEquals(20, s.visibleCount)
        assertEquals(20, s.otherSection.size)
        assertEquals(25, s.filteredTasks.size)
        assertTrue(s.hasMore)
        assertFalse(TaskListStateBuilder.build(tasks, today, TaskListQuery(visibleLimit = 40)).hasMore)
    }

    @Test
    fun sortOrders() {
        val tasks = listOf(
            task("done-high", done = true, priority = TaskPriority.URGENT, time = "08:00"),
            task("late-low", priority = TaskPriority.LOW, time = "18:00"),
            task("early-mid", time = "09:00"),
            task("notime-high", priority = TaskPriority.HIGH)
        )
        fun order(o: TaskSortOrder) = TaskListStateBuilder.build(tasks, today, TaskListQuery(sortOrder = o)).todaySection.map { it.title }
        assertEquals(listOf("early-mid", "late-low", "notime-high", "done-high"), order(TaskSortOrder.TIME))
        assertEquals(listOf("notime-high", "early-mid", "late-low", "done-high"), order(TaskSortOrder.PRIORITY))
        assertEquals(tasks.map { it.title }, order(TaskSortOrder.DEFAULT))
    }

    @Test
    fun emptyInput() {
        val s = TaskListStateBuilder.build(emptyList(), today, TaskListQuery())
        assertTrue(s.isEmpty)
        assertEquals(0, s.todayCategoryCounts[TaskListQuery.ALL_CATEGORIES])
    }

    @Test
    fun tagFilterKeepsOnlyTaggedTasksAndTagsAreCountedAndSearchable() {
        val tasks = listOf(
            task("a").copy(tags = "پروژه آلفا, فوری"),
            task("b").copy(tags = "فوری"),
            task("c")
        )
        val state = TaskListStateBuilder.build(tasks, today, TaskListQuery(tag = "#فوری"))
        assertEquals(listOf("a", "b"), state.filteredTasks.map { it.title })
        assertEquals(listOf("فوری" to 2, "پروژه آلفا" to 1), state.tagCounts)
        assertEquals(listOf("a"), TaskListStateBuilder.build(tasks, today, TaskListQuery(search = "آلفا")).filteredTasks.map { it.title })
    }
}
