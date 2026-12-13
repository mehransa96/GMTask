package com.example.desktop

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.desktop.data.DesktopRepository
import com.example.desktop.data.DesktopStore
import com.example.desktop.sync.DesktopSyncEngine
import com.example.desktop.sync.DesktopGoogleTasks
import com.example.ui.designsystem.SettingsPage
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

enum class Screen(val title: String, val icon: ImageVector) {
    TASKS("وظایف", Icons.Outlined.CheckCircle),
    CALENDAR("تقویم", Icons.Outlined.CalendarMonth),
    NOTES("یادداشت‌ها", Icons.Outlined.EditNote),
    REPORTS("گزارش", Icons.Outlined.BarChart),
    DASTYAR("دستیار", Icons.Outlined.AutoAwesome),
    SETTINGS("تنظیمات", Icons.Outlined.Settings)
}

/** Where the desktop app keeps its database: %APPDATA%\GMTask on Windows, ~/.gmtask elsewhere. */
fun defaultDataDir(): File {
    System.getenv("GMTASK_DATA_DIR")?.let { return File(it) }
    val appData = System.getenv("APPDATA")
    return if (appData != null) File(appData, "GMTask") else File(System.getProperty("user.home"), ".gmtask")
}

/**
 * Process-wide state of the desktop app: storage, the single write path, cloud sync, and the UI
 * preferences (screen, theme). Blocking work (SQLite, HTTP) runs on [Dispatchers.IO].
 */
class AppState(
    val store: DesktopStore,
    val repository: DesktopRepository,
    val sync: DesktopSyncEngine,
    private val scope: CoroutineScope
) {
    val googleTasks = DesktopGoogleTasks(store, repository, scope)
    var screen by mutableStateOf(Screen.TASKS)
    var settingsPage by mutableStateOf(SettingsPage.APPEARANCE)

    /** «دستیار»: text, AI, file and image tools and the global Windows shortcuts. */
    val dastyar: com.example.desktop.dastyar.DastyarState by lazy {
        com.example.desktop.dastyar.DastyarState(store, scope, defaultDataDir()).also { d ->
            d.notify = ::notify
            d.openTab = { t -> d.tab = t; screen = Screen.DASTYAR }
        }
    }
    /** Incremented to ask the current screen to start a new task (Ctrl+N, menu). */
    var newTaskRequests by mutableStateOf(0)
    /** Incremented to focus the search field (Ctrl+F). */
    var searchRequests by mutableStateOf(0)

    var themePreset by mutableStateOf(ThemePreset.fromId(store.getSetting(KEY_PRESET)))
        private set
    var themeMode by mutableStateOf(ThemeMode.fromId(store.getSetting(KEY_MODE)) ?: ThemeMode.SYSTEM)
        private set

    /** Tasks to finish per day, shown in the report (shared DailyGoal rules). */
    var dailyGoal by mutableStateOf(store.getSetting(KEY_DAILY_GOAL)?.toIntOrNull()?.coerceIn(com.example.util.DailyGoal.RANGE) ?: com.example.util.DailyGoal.DEFAULT)
        private set
    fun chooseDailyGoal(goal: Int) {
        dailyGoal = goal.coerceIn(com.example.util.DailyGoal.RANGE)
        io { store.setSetting(KEY_DAILY_GOAL, dailyGoal.toString()) }
    }

    fun choosePreset(p: ThemePreset) { themePreset = p; io { store.setSetting(KEY_PRESET, p.id) } }
    fun chooseMode(m: ThemeMode) { themeMode = m; io { store.setSetting(KEY_MODE, m.id) } }

    /** Persian (۱۲۳) instead of Latin (123) digits in the interface; off by default. */
    var persianDigits by mutableStateOf(store.getSetting(KEY_PERSIAN_DIGITS) == "true")
        private set

    fun choosePersianDigits(on: Boolean) {
        persianDigits = on
        com.example.calendar.PersianText.usePersianDigits = on
        io { store.setSetting(KEY_PERSIAN_DIGITS, on.toString()) }
    }

    fun io(block: () -> Unit) {
        scope.launch(Dispatchers.IO) { block() }
    }

    fun syncNow() = io { sync.syncNow() }

    /** Messages at the bottom of the window (deletions with «بازگردانی»). */
    val snackbar = SnackbarHostState()

    /** Deletes and offers to bring the tasks back, like the phone app. */
    fun deleteTasksWithUndo(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        io { repository.deleteTasks(tasks) }
        val label = if (tasks.size == 1) "«${tasks.single().title}» حذف شد" else "${com.example.calendar.PersianText.toPersianDigits(tasks.size.toString())} وظیفه حذف شد"
        offerUndo(label) { io { repository.restoreTasks(tasks) } }
    }

    /** Moves overdue tasks to today; «بازگردانی» puts each back on its old day. */
    fun moveToTodayWithUndo(tasks: List<TaskEntity>, today: String) {
        if (tasks.isEmpty()) return
        val previous = tasks.groupBy { it.dueDateJalali }
        io { repository.rescheduleTasks(tasks, today) }
        offerUndo("${com.example.calendar.PersianText.toPersianDigits(tasks.size.toString())} وظیفه به امروز منتقل شد") {
            io { previous.forEach { (date, group) -> repository.rescheduleTasks(group, date) } }
        }
    }

    fun deleteNoteWithUndo(note: NoteEntity) {
        io { repository.deleteNote(note) }
        offerUndo("یادداشت «${note.title.ifBlank { "بدون عنوان" }}» حذف شد") { io { repository.restoreNote(note) } }
    }

    /** A short confirmation at the bottom of the window. */
    fun notify(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    private fun offerUndo(message: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, actionLabel = "بازگردانی", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    companion object {
        private const val KEY_PRESET = "ui.themePreset"
        private const val KEY_MODE = "ui.themeMode"
        private const val KEY_PERSIAN_DIGITS = "ui.persianDigits"
        private const val KEY_DAILY_GOAL = "ui.dailyGoal"
    }
}
