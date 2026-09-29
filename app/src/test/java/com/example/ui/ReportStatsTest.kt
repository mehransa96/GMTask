package com.example.ui

import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportStatsTest {
    private fun task(category: String, done: Boolean) =
        TaskEntity(title = "t", category = category, dueDateJalali = "1403/07/01", isCompleted = done)

    @Test
    fun includesCustomCategoriesAndCountsEveryTask() {
        val tasks = listOf(
            task("کاری", true), task("کاری", false), task("باشگاه", true),
            task("پروژه X", false), task("پروژه X", false), task("پروژه X", true), task(" ", false)
        )
        val stats = ReportStats.byCategory(tasks)
        assertEquals(
            listOf(
                CategoryStat("پروژه X", 1, 3),
                CategoryStat("کاری", 1, 2),
                CategoryStat("باشگاه", 1, 1),
                CategoryStat(ReportStats.UNCATEGORIZED, 0, 1)
            ),
            stats
        )
        assertEquals(tasks.size, stats.sumOf { it.total })
    }
}
