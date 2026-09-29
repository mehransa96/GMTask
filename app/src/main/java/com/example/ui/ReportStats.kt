package com.example.ui

import com.example.data.TaskEntity

data class CategoryStat(val category: String, val completed: Int, val total: Int)

/** Pure aggregations for the report screen. */
object ReportStats {
    /**
     * Completed/total per category, busiest first. Built from the tasks themselves: the report
     * used to count only six built-in category names, so tasks in custom or AI-suggested
     * categories were missing from the breakdown.
     */
    fun byCategory(tasks: List<TaskEntity>): List<CategoryStat> =
        tasks.groupBy { it.category.trim().ifEmpty { UNCATEGORIZED } }
            .map { (category, inCategory) -> CategoryStat(category, inCategory.count { it.isCompleted }, inCategory.size) }
            .sortedWith(compareByDescending<CategoryStat> { it.total }.thenBy { it.category })

    const val UNCATEGORIZED = "عمومی"
}
