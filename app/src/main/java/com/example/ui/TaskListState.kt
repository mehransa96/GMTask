package com.example.ui

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskSortOrder
import com.example.util.Tags

enum class TaskStatusFilter(val titleFa: String) {
    ALL("همه"),
    PENDING("در انتظار"),
    COMPLETED("انجام‌شده")
}

/** Everything the user controls on the task list: search, filters, sort, focus mode, paging. */
data class TaskListQuery(
    val search: String = "",
    val category: String? = ALL_CATEGORIES,
    val status: TaskStatusFilter = TaskStatusFilter.ALL,
    /** Only tasks carrying this tag (null = any). */
    val tag: String? = null,
    val sortOrder: TaskSortOrder = TaskSortOrder.DEFAULT,
    val focusMode: Boolean = false,
    val visibleLimit: Int = INITIAL_PAGE_SIZE
) {
    companion object {
        const val ALL_CATEGORIES = "همه"
        const val INITIAL_PAGE_SIZE = 20
        const val PAGE_INCREMENT = 20
    }
}

/** Where a task sits in the list, by its due date relative to today. */
enum class TaskSectionKind(val titleFa: String) {
    OVERDUE("عقب‌افتاده"),
    TODAY("امروز"),
    TOMORROW("فردا"),
    NEXT_7_DAYS("هفت روز آینده"),
    LATER("بعداً"),
    PAST_DONE("انجام‌شده‌های گذشته")
}

data class TaskSection(val kind: TaskSectionKind, val tasks: List<TaskEntity>)

/**
 * Render-ready task list. Computed in the ViewModel (off the main thread) instead of inside the
 * composable, where it previously re-ran filtering, sorting and counting on recomposition.
 */
data class TaskListState(
    /** All tasks matching the filters (before paging); used for "select all" and counts. */
    val filteredTasks: List<TaskEntity> = emptyList(),
    /**
     * The paged part of [filteredTasks] grouped by due date (overdue, today, tomorrow, next 7
     * days, later, completed in the past), each sorted; empty sections are left out.
     */
    val sections: List<TaskSection> = emptyList(),
    val visibleCount: Int = 0,
    val hasMore: Boolean = false,
    val todayCompletedCount: Int = 0,
    val todayTotalCount: Int = 0,
    val focusCompletedCount: Int = 0,
    val focusTotalCount: Int = 0,
    /** Counts for the status chips, over all tasks. */
    val statusCounts: Map<TaskStatusFilter, Int> = emptyMap(),
    /** Today's task count per category, plus [TaskListQuery.ALL_CATEGORIES] for the total. */
    val todayCategoryCounts: Map<String, Int> = emptyMap(),
    /** Every task tag in use with its count, most used first (drives the tag filter). */
    val tagCounts: List<Pair<String, Int>> = emptyList(),
    /** Every open task matching the filters whose day has passed (not only the shown page). */
    val overdueTasks: List<TaskEntity> = emptyList()
) {
    val isEmpty: Boolean get() = filteredTasks.isEmpty()

    /** Tasks due today among the shown ones (all shown tasks in focus mode). */
    val todaySection: List<TaskEntity> get() = sections.firstOrNull { it.kind == TaskSectionKind.TODAY }?.tasks.orEmpty()

    /** Every shown task not due today, in section order. */
    val otherSection: List<TaskEntity> get() = sections.filter { it.kind != TaskSectionKind.TODAY }.flatMap { it.tasks }
}

object TaskListStateBuilder {
    private const val NO_TIME = "99:99"

    private fun TaskEntity.isHighPriority() = priority == TaskPriority.HIGH || priority == TaskPriority.URGENT

    private fun TaskStatusFilter.matches(task: TaskEntity) = when (this) {
        TaskStatusFilter.ALL -> true
        TaskStatusFilter.PENDING -> !task.isCompleted
        TaskStatusFilter.COMPLETED -> task.isCompleted
    }

    fun build(allTasks: List<TaskEntity>, todayJalali: String, query: TaskListQuery): TaskListState {
        val dueToday = allTasks.filter { it.dueDateJalali == todayJalali }
        val focusTasks = dueToday.filter { it.isHighPriority() }

        val filtered = if (query.focusMode) {
            focusTasks.filter { query.status.matches(it) }
        } else {
            allTasks.filter { task ->
                val matchesQuery = query.search.isBlank() ||
                    PersianText.matchesSearch(task.title, query.search) ||
                    PersianText.matchesSearch(task.description, query.search) ||
                    PersianText.matchesSearch(task.category, query.search) ||
                    PersianText.matchesSearch(task.tags, query.search)
                val matchesCategory = query.category == null ||
                    query.category == TaskListQuery.ALL_CATEGORIES ||
                    task.category == query.category
                val matchesTag = query.tag == null || Tags.has(task.tags, query.tag)
                matchesQuery && matchesCategory && matchesTag && query.status.matches(task)
            }
        }

        // Order everything by section first, then page: a low-priority overdue task must not
        // fall off the first page behind tasks due next month.
        val todayDate = JalaliDate.parse(todayJalali)
        val grouped: Map<TaskSectionKind, List<TaskEntity>> = if (query.focusMode) {
            mapOf(TaskSectionKind.TODAY to filtered)
        } else {
            filtered.groupBy { sectionOf(it, todayJalali, todayDate) }
        }
        val ordered = TaskSectionKind.entries.mapNotNull { kind ->
            val tasks = grouped[kind] ?: return@mapNotNull null
            TaskSection(kind, sortSection(kind, tasks, query.sortOrder))
        }
        val visibleLimit = query.visibleLimit.coerceAtLeast(0)
        var remaining = visibleLimit
        val pagedSections = ArrayList<TaskSection>()
        for (section in ordered) {
            if (remaining <= 0) break
            val shown = section.tasks.take(remaining)
            remaining -= shown.size
            pagedSections += TaskSection(section.kind, shown)
        }
        val visibleCount = visibleLimit - remaining

        val categoryCounts = HashMap<String, Int>().apply {
            put(TaskListQuery.ALL_CATEGORIES, dueToday.size)
            dueToday.forEach { merge(it.category, 1, Int::plus) }
        }

        return TaskListState(
            filteredTasks = filtered,
            sections = pagedSections,
            visibleCount = visibleCount,
            hasMore = filtered.size > visibleCount,
            todayCompletedCount = dueToday.count { it.isCompleted },
            todayTotalCount = dueToday.size,
            focusCompletedCount = focusTasks.count { it.isCompleted },
            focusTotalCount = focusTasks.size,
            statusCounts = TaskStatusFilter.entries.associateWith { status -> allTasks.count { status.matches(it) } },
            todayCategoryCounts = categoryCounts,
            tagCounts = Tags.counts(allTasks.map { it.tags }),
            overdueTasks = grouped[TaskSectionKind.OVERDUE].orEmpty()
        )
    }

    /** Within a day: open tasks first, then by the chosen order. DEFAULT keeps repository order. */
    private fun sortToday(tasks: List<TaskEntity>, order: TaskSortOrder): List<TaskEntity> = when (order) {
        TaskSortOrder.CATEGORY -> tasks.sortedWith(
            compareBy<TaskEntity> { it.isCompleted }.thenBy { it.category }
                .thenByDescending { it.priority.level }.thenBy { it.dueTime ?: NO_TIME }
        )
        TaskSortOrder.TIME -> tasks.sortedWith(
            compareBy<TaskEntity> { it.isCompleted }.thenBy { it.dueTime ?: NO_TIME }.thenByDescending { it.priority.level }
        )
        TaskSortOrder.PRIORITY -> tasks.sortedWith(
            compareBy<TaskEntity> { it.isCompleted }.thenByDescending { it.priority.level }.thenBy { it.dueTime ?: NO_TIME }
        )
        TaskSortOrder.DEFAULT -> tasks
    }

    /** Section of [task]: open past tasks are overdue, done past tasks go to the end. */
    fun sectionOf(task: TaskEntity, todayJalali: String, today: JalaliDate?): TaskSectionKind {
        if (task.dueDateJalali == todayJalali) return TaskSectionKind.TODAY
        val due = JalaliDate.parse(task.dueDateJalali)
        if (due == null || today == null) return TaskSectionKind.LATER
        val days = due.toEpochDay() - today.toEpochDay()
        return when {
            days < 0 -> if (task.isCompleted) TaskSectionKind.PAST_DONE else TaskSectionKind.OVERDUE
            days == 0L -> TaskSectionKind.TODAY
            days == 1L -> TaskSectionKind.TOMORROW
            days <= 7L -> TaskSectionKind.NEXT_7_DAYS
            else -> TaskSectionKind.LATER
        }
    }

    private fun sortSection(kind: TaskSectionKind, tasks: List<TaskEntity>, order: TaskSortOrder): List<TaskEntity> = when (kind) {
        TaskSectionKind.TODAY, TaskSectionKind.TOMORROW -> sortToday(tasks, order)
        // Most recent first: what you finished yesterday matters more than last month.
        TaskSectionKind.PAST_DONE -> tasks.sortedByDescending { it.dueDateJalali }
        else -> when (order) {
            TaskSortOrder.CATEGORY -> tasks.sortedWith(
                compareBy<TaskEntity> { it.category }.thenBy { it.dueDateJalali }.thenByDescending { it.priority.level }
            )
            TaskSortOrder.PRIORITY -> tasks.sortedWith(
                compareByDescending<TaskEntity> { it.priority.level }.thenBy { it.dueDateJalali }.thenBy { it.dueTime ?: NO_TIME }
            )
            // Chronological; ties keep the repository order (open first, by priority).
            else -> tasks.sortedWith(compareBy<TaskEntity> { it.dueDateJalali }.thenBy { it.isCompleted }.thenBy { it.dueTime ?: NO_TIME })
        }
    }
}
