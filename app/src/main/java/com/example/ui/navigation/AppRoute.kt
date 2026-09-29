package com.example.ui.navigation

import com.example.ui.MainTab

/** Navigation routes. Bottom-bar tabs map 1:1 to [MainTab]; the rest are full screens. */
object AppRoute {
    const val TASKS = "tasks"
    const val CALENDAR = "calendar"
    const val NOTES = "notes"
    const val ASSISTANT = "assistant"
    const val REPORT = "report"
    const val SETTINGS = "settings"
    const val TASK_MANAGER = "task_manager"

    const val START = TASKS
}

val MainTab.route: String
    get() = when (this) {
        MainTab.TASKS -> AppRoute.TASKS
        MainTab.CALENDAR -> AppRoute.CALENDAR
        MainTab.NOTES -> AppRoute.NOTES
        MainTab.AI_PLANNER -> AppRoute.ASSISTANT
        MainTab.WEEKLY_REPORT -> AppRoute.REPORT
    }

/** The tab a route belongs to, or null for full screens such as settings. */
fun tabForRoute(route: String?): MainTab? = MainTab.entries.firstOrNull { it.route == route }
