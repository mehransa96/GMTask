package com.example.desktop.ui

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskCategories
import com.example.data.TaskEntity

/** Smart lists in the task sidebar. */
enum class TaskFilter(val title: String) {
    TODAY("امروز"),
    UPCOMING(com.example.calendar.PersianText.toPersianDigits("7 روز آینده")),
    OVERDUE("عقب‌افتاده"),
    ALL("همه وظایف"),
    COMPLETED("انجام‌شده")
}

/** Pure selection/grouping logic for the task list (unit tested). */
object TaskFilters {
    fun matches(task: TaskEntity, filter: TaskFilter, today: JalaliDate): Boolean {
        val due = JalaliDate.parse(task.dueDateJalali)?.toEpochDay()
        val t = today.toEpochDay()
        return when (filter) {
            TaskFilter.TODAY -> !task.isCompleted && due != null && due <= t // today plus anything overdue
            TaskFilter.UPCOMING -> !task.isCompleted && due != null && due in t..(t + 7)
            TaskFilter.OVERDUE -> !task.isCompleted && due != null && due < t
            TaskFilter.ALL -> !task.isCompleted
            TaskFilter.COMPLETED -> task.isCompleted
        }
    }

    fun select(tasks: List<TaskEntity>, filter: TaskFilter, category: String?, query: String, today: JalaliDate, tag: String? = null): List<TaskEntity> =
        tasks.asSequence()
            .filter { matches(it, filter, today) }
            .filter { category == null || it.category == category }
            .filter { tag == null || com.example.util.Tags.has(it.tags, tag) }
            .filter { query.isBlank() || PersianText.matchesSearch(it.title + " " + it.description + " " + it.category + " " + it.tags, query) }
            .sortedWith(
                if (filter == TaskFilter.COMPLETED) compareByDescending { it.completedTimestamp ?: 0L }
                else compareBy<TaskEntity>({ it.dueDateJalali }, { it.dueTime ?: "99:99" }, { -it.priority.level }, { it.createdAt })
            )
            .toList()

    /** Consecutive runs of tasks with the same due date, in list order. */
    fun groupByDate(tasks: List<TaskEntity>): List<Pair<String, List<TaskEntity>>> {
        val groups = LinkedHashMap<String, MutableList<TaskEntity>>()
        tasks.forEach { groups.getOrPut(it.dueDateJalali) { mutableListOf() } += it }
        return groups.map { it.key to it.value }
    }

    /**
     * The built-in categories followed by any other category used by a task (custom categories
     * created on the phone), so their tasks can be listed and edited here too.
     */
    fun categoryNames(tasks: List<TaskEntity>): List<String> {
        val builtIn = TaskCategories.ALL_CATEGORIES.map { it.titleFa }
        val custom = tasks.asSequence().map { it.category.trim() }.filter { it.isNotEmpty() && it !in builtIn }.distinct().sorted().toList()
        return builtIn + custom
    }

    fun count(tasks: List<TaskEntity>, filter: TaskFilter, today: JalaliDate): Int = tasks.count { matches(it, filter, today) }
}
