package com.example.ui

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

/**
 * Render-ready task list. Computed in the ViewModel (off the main thread) instead of inside the
 * composable, where it previously re-ran filtering, sorting and counting on recomposition.
 */
data class TaskListState(
    /** All tasks matching the filters (before paging); used for "select all" and counts. */
    val filteredTasks: List<TaskEntity> = emptyList(),
    /** The paged part of [filteredTasks] due today (or all of it in focus mode), sorted. */
    val todaySection: List<TaskEntity> = emptyList(),
    /** The paged part of [filteredTasks] due on other days, sorted. */
    val otherSection: List<TaskEntity> = emptyList(),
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
    val tagCounts: List<Pair<String, Int>> = emptyList()
) {
    val isEmpty: Boolean get() = filteredTasks.isEmpty()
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

        val visible = filtered.take(query.visibleLimit.coerceAtLeast(0))
        val todayBase = if (query.focusMode) visible else visible.filter { it.dueDateJalali == todayJalali }
        val otherBase = if (query.focusMode) emptyList() else visible.filter { it.dueDateJalali != todayJalali }

        val categoryCounts = HashMap<String, Int>().apply {
            put(TaskListQuery.ALL_CATEGORIES, dueToday.size)
            dueToday.forEach { merge(it.category, 1, Int::plus) }
        }

        return TaskListState(
            filteredTasks = filtered,
            todaySection = sortToday(todayBase, query.sortOrder),
            otherSection = sortOther(otherBase, query.sortOrder),
            visibleCount = visible.size,
            hasMore = filtered.size > visible.size,
            todayCompletedCount = dueToday.count { it.isCompleted },
            todayTotalCount = dueToday.size,
            focusCompletedCount = focusTasks.count { it.isCompleted },
            focusTotalCount = focusTasks.size,
            statusCounts = TaskStatusFilter.entries.associateWith { status -> allTasks.count { status.matches(it) } },
            todayCategoryCounts = categoryCounts,
            tagCounts = Tags.counts(allTasks.map { it.tags })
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

    private fun sortOther(tasks: List<TaskEntity>, order: TaskSortOrder): List<TaskEntity> = when (order) {
        TaskSortOrder.CATEGORY -> tasks.sortedWith(
            compareBy<TaskEntity> { it.isCompleted }.thenBy { it.category }
                .thenBy { it.dueDateJalali }.thenByDescending { it.priority.level }
        )
        else -> tasks
    }
}
