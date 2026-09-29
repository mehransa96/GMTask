package com.example.ui.navigation

/**
 * Something an external entry point (reminder notification, home-screen widget) asked the app
 * to show. Held by [com.example.ui.AppViewModel] until the UI is unlocked and consumes it, so an
 * action is applied exactly once: not lost behind the lock screen, and not replayed when the
 * activity is recreated on rotation.
 */
sealed interface LaunchAction {
    data object AddTask : LaunchAction
    data class OpenTask(val taskId: Long) : LaunchAction

    companion object {
        /** Maps launch-intent extras to an action; a task to open wins over "add task". */
        fun from(openAddTask: Boolean, openTaskId: Long): LaunchAction? = when {
            openTaskId > 0L -> OpenTask(openTaskId)
            openAddTask -> AddTask
            else -> null
        }
    }
}
