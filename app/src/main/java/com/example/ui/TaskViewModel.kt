package com.example.ui

import androidx.annotation.StringRes
import com.example.R

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.ai.AiErrors
import com.example.ai.AiRequestConfig
import com.example.ai.DailyPulse
import com.example.ai.GeminiAiAssistant
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.TaskSortOrder
import com.example.sync.SyncStatus
import com.example.util.SoundEffectManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Task list, filters, pagination and task actions (tasks tab, calendar actions, AI tab actions).
 *
 * Other concerns live in their own ViewModels: [AppViewModel] (shell, lock, theme),
 * [SettingsViewModel], [NotesViewModel], [CalendarViewModel] and [AssistantViewModel].
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TaskViewModel(application: Application) : AndroidViewModel(application) {

    /** User-facing copy comes from resources (translations, no literals in logic). */
    private fun text(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    private val context = application.applicationContext
    private val container = AppContainer.from(application)
    private val repository = container.taskRepository
    private val preferences = container.preferences
    private val syncManager = container.syncManager

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    // ---------------------------------------------------------------------------------------------
    // Data
    // ---------------------------------------------------------------------------------------------

    /** App-wide "today"; rolls over at midnight and on resume (see TodayClock). */
    val today: StateFlow<JalaliDate> = container.todayClock.today

    val allTasks: StateFlow<List<TaskEntity>> = repository.getAllTasks().state(emptyList())
    val allCategories: StateFlow<List<String>> = repository.getAllCategories().state(emptyList())
    val allNotes: StateFlow<List<NoteEntity>> = repository.getAllNotes().state(emptyList())

    val todayTasks: StateFlow<List<TaskEntity>> =
        today.flatMapLatest { repository.getTasksByDate(it.formatNumeric(false)) }.state(emptyList())

    val todayPendingCount: StateFlow<Int> = todayTasks.map { tasks -> tasks.count { !it.isCompleted } }.state(0)

    val syncStatus: StateFlow<SyncStatus> = syncManager.syncStatus

    private val aiConfig: StateFlow<AiRequestConfig> =
        container.aiSettingsRepository.aiConfigFlow.state(AiRequestConfig())

    // ---------------------------------------------------------------------------------------------
    // Layout preferences shown on the task list
    // ---------------------------------------------------------------------------------------------

    val isTwoColumnLayout: StateFlow<Boolean> = preferences.twoColumnLayout.state(false)
    val dailyGoal: StateFlow<Int> = preferences.dailyGoal.state(com.example.util.DailyGoal.DEFAULT)

    fun setDailyGoal(goal: Int) {
        viewModelScope.launch { preferences.setDailyGoal(goal) }
    }

    fun setTwoColumnLayout(enabled: Boolean) {
        viewModelScope.launch { preferences.setTwoColumnLayout(enabled) }
    }


    // ---------------------------------------------------------------------------------------------
    // Filters, sorting, focus mode and pagination
    // ---------------------------------------------------------------------------------------------

    private val _query = MutableStateFlow(TaskListQuery())
    val query: StateFlow<TaskListQuery> = _query.asStateFlow()

    /** Filtered, sorted and paged list plus its counters, computed off the main thread. */
    val taskListState: StateFlow<TaskListState> =
        combine(allTasks, today, _query) { tasks, day, q ->
            TaskListStateBuilder.build(tasks, day.formatNumeric(false), q)
        }.flowOn(Dispatchers.Default).state(TaskListState())

    /** Changing what is shown starts again from the first page. */
    private fun updateQuery(resetPaging: Boolean = true, transform: (TaskListQuery) -> TaskListQuery) {
        _query.update { current ->
            val next = transform(current)
            if (resetPaging) next.copy(visibleLimit = TaskListQuery.INITIAL_PAGE_SIZE) else next
        }
    }

    fun setSearchQuery(search: String) = updateQuery { it.copy(search = search) }

    fun setCategoryFilter(category: String?) = updateQuery { it.copy(category = category) }

    fun setStatusFilter(filter: TaskStatusFilter) = updateQuery { it.copy(status = filter) }

    fun setTagFilter(tag: String?) = updateQuery { it.copy(tag = tag) }

    fun setTaskSortOrder(sortOrder: TaskSortOrder) = updateQuery(resetPaging = false) { it.copy(sortOrder = sortOrder) }

    fun toggleFocusMode() = updateQuery { it.copy(focusMode = !it.focusMode) }

    fun setFocusMode(enabled: Boolean) = updateQuery { it.copy(focusMode = enabled) }

    fun loadMoreTasks() = updateQuery(resetPaging = false) {
        it.copy(visibleLimit = it.visibleLimit + TaskListQuery.PAGE_INCREMENT)
    }

    // ---------------------------------------------------------------------------------------------
    // Feedback: celebrations, recurrence notice, daily pulse
    // ---------------------------------------------------------------------------------------------

    private val _showConfettiBurst = MutableStateFlow(false)
    val showConfettiBurst: StateFlow<Boolean> = _showConfettiBurst.asStateFlow()

    private val _showAllDoneCelebration = MutableStateFlow(false)
    val showAllDoneCelebration: StateFlow<Boolean> = _showAllDoneCelebration.asStateFlow()

    private val _recurringNotification = MutableStateFlow<String?>(null)
    val recurringNotification: StateFlow<String?> = _recurringNotification.asStateFlow()

    private val _dailyPulse = MutableStateFlow<DailyPulse?>(null)
    val dailyPulse: StateFlow<DailyPulse?> = _dailyPulse.asStateFlow()

    private val _isDailyPulseLoading = MutableStateFlow(false)
    val isDailyPulseLoading: StateFlow<Boolean> = _isDailyPulseLoading.asStateFlow()

    fun dismissConfettiBurst() {
        _showConfettiBurst.value = false
    }

    fun dismissAllDoneCelebration() {
        _showAllDoneCelebration.value = false
    }

    fun dismissRecurringNotification() {
        _recurringNotification.value = null
    }

    init {
        // Recompute the Daily Pulse locally whenever tasks change. This never calls a remote AI
        // model: earlier versions sent the user's task titles to Gemini on every checkbox tap.
        viewModelScope.launch {
            allTasks.combine(todayTasks) { all, today -> all to today }
                .debounce(PULSE_DEBOUNCE_MS)
                .collectLatest { (all, today) -> calculateDailyPulse(all, today, useAi = false) }
        }
    }

    /** Explicit user refresh: may use the configured AI provider for a conversational summary. */
    fun refreshDailyPulse() {
        viewModelScope.launch { calculateDailyPulse(allTasks.value, todayTasks.value, useAi = true) }
    }

    private suspend fun calculateDailyPulse(all: List<TaskEntity>, today: List<TaskEntity>, useAi: Boolean) {
        _isDailyPulseLoading.value = true
        try {
            _dailyPulse.value = GeminiAiAssistant.generateDailyPulse(all, today, allNotes.value, if (useAi) aiConfig.value else null)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Keep the last known pulse; the local summary does not fail in practice.
        } finally {
            _isDailyPulseLoading.value = false
        }
    }

    // ---------------------------------------------------------------------------------------------
    // AI quick add
    // ---------------------------------------------------------------------------------------------

    private val _isAiTaskCreating = MutableStateFlow(false)
    val isAiTaskCreating: StateFlow<Boolean> = _isAiTaskCreating.asStateFlow()

    private val _lastAiCreatedTask = MutableStateFlow<TaskEntity?>(null)
    val lastAiCreatedTask: StateFlow<TaskEntity?> = _lastAiCreatedTask.asStateFlow()

    private val _aiCreationFeedback = MutableStateFlow<String?>(null)
    val aiCreationFeedback: StateFlow<String?> = _aiCreationFeedback.asStateFlow()

    fun clearAiCreationFeedback() {
        _lastAiCreatedTask.value = null
        _aiCreationFeedback.value = null
    }

    /**
     * Parses free-form (Persian) input with the configured AI provider into a task. If the AI is
     * unavailable the text is still saved as a task for today, so input is never lost.
     */
    fun createTaskWithGemini(
        userInput: String,
        onSuccess: ((TaskEntity) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val cleanInput = userInput.trim()
        if (cleanInput.isEmpty()) return

        viewModelScope.launch {
            _isAiTaskCreating.value = true
            try {
                val suggestion = GeminiAiAssistant.analyzeTaskInput(cleanInput, aiConfig.value)
                val newTask = TaskEntity(
                    title = suggestion.title.ifBlank { cleanInput },
                    dueDateJalali = suggestion.suggestedDateJalali,
                    dueTime = suggestion.suggestedTime.takeIf { it.isNotBlank() },
                    priority = suggestion.priority,
                    category = suggestion.category,
                    hasAlarm = suggestion.hasAlarm,
                    description = suggestion.reasoning
                )
                val saved = newTask.copy(id = repository.insertTask(newTask))
                _lastAiCreatedTask.value = saved
                val timeLabel = saved.dueTime?.let { text(R.string.task_view_model_01, JalaliDate.toPersianDigits(it)) } ?: ""
                _aiCreationFeedback.value =
                    text(R.string.task_view_model_02, saved.title, saved.priority.titleFa, JalaliDate.toPersianDigits(saved.dueDateJalali), timeLabel)
                preferences.recordVoiceCommand(cleanInput, saved.category)
                onSuccess?.invoke(saved)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val fallback = TaskEntity(
                    title = cleanInput,
                    dueDateJalali = today.value.formatNumeric(false),
                    priority = TaskPriority.MEDIUM,
                    category = "عمومی"
                )
                val saved = fallback.copy(id = repository.insertTask(fallback))
                _lastAiCreatedTask.value = saved
                _aiCreationFeedback.value = text(R.string.task_view_model_03, saved.title)
                onError?.invoke(AiErrors.userMessage(e))
            } finally {
                _isAiTaskCreating.value = false
            }
        }
    }

    fun addRecentVoiceCommand(commandText: String, categoryHint: String? = null) {
        viewModelScope.launch { preferences.recordVoiceCommand(commandText, categoryHint) }
    }

    // ---------------------------------------------------------------------------------------------
    // Task actions
    // ---------------------------------------------------------------------------------------------

    fun quickAddTask(title: String, category: String = "کاری") {
        if (title.isBlank()) return
        saveTask(
            TaskEntity(
                title = title.trim(),
                dueDateJalali = today.value.formatNumeric(false),
                priority = TaskPriority.MEDIUM,
                category = category
            )
        )
    }

    fun saveTask(task: TaskEntity) = runSafely("save") { repository.saveTask(task) }

    /** Saves an open copy of [task] and hands it back (with its id) so it can be edited right away. */
    fun duplicateTask(task: TaskEntity, onSaved: (TaskEntity) -> Unit = {}) = runSafely("duplicate") {
        val copy = com.example.util.TaskActions.duplicate(task)
        val id = repository.insertTask(copy)
        onSaved(copy.copy(id = id))
    }

    fun deleteTask(task: TaskEntity) = runSafely("delete") { repository.deleteTask(task) }

    /**
     * Undo for a delete: re-inserts the task with its sync id (cancelling the pending cloud
     * deletion). Previously undo called saveTask(), which became an UPDATE of the already
     * deleted row, a silent no-op, so undo never restored anything.
     */
    fun restoreTask(task: TaskEntity) = runSafely("restore") { repository.insertTask(task) }

    fun batchDeleteTasks(tasks: List<TaskEntity>) = runSafely("batch delete") { repository.deleteTasks(tasks) }

    fun deleteTaskWithSeriesOption(task: TaskEntity, deleteEntireSeries: Boolean) = runSafely("delete series") {
        if (deleteEntireSeries && task.recurrence != TaskRecurrence.NONE) {
            repository.deleteRecurringSeries(task.parentRecurringTaskId ?: task.id)
        } else {
            repository.deleteTask(task)
        }
    }

    fun toggleTaskCompletion(task: TaskEntity, isCompleted: Boolean) = runSafely("toggle") {
        val nextOccurrence = repository.setTaskCompleted(task, isCompleted)
        if (!isCompleted) return@runSafely

        celebrateCompletion()
        nextOccurrence?.let {
            _recurringNotification.value =
                text(R.string.task_view_model_04, JalaliDate.toPersianDigits(it.dueDateJalali))
        }
        if (task.dueDateJalali == today.value.formatNumeric(false)) {
            val currentToday = todayTasks.value
            val stillPending = currentToday.count { it.id != task.id && !it.isCompleted }
            if (stillPending == 0 && currentToday.isNotEmpty()) _showAllDoneCelebration.value = true
        }
    }

    /** Moves tasks to today (+[daysFromToday]); used by "overdue → today" and the selection bar. */
    fun rescheduleTasks(tasks: List<TaskEntity>, daysFromToday: Int) = runSafely("reschedule") {
        repository.rescheduleTasks(tasks, today.value.plusDays(daysFromToday).formatNumeric(false))
    }

    /** Ticks or unticks the subtask on [lineIndex] of the task's description. */
    fun toggleSubtask(task: TaskEntity, lineIndex: Int) = runSafely("subtask") {
        repository.editTask(task) { it.copy(description = com.example.util.NoteChecklist.toggle(it.description, lineIndex)) }
    }

    fun rescheduleTasksTo(tasks: List<TaskEntity>, dateJalali: String) = runSafely("reschedule") {
        repository.rescheduleTasks(tasks, dateJalali)
    }

    fun batchSetCompleted(tasks: List<TaskEntity>, isCompleted: Boolean) = runSafely("batch toggle") {
        repository.setTasksCompleted(tasks, isCompleted)
        if (isCompleted) celebrateCompletion()
    }

    private suspend fun celebrateCompletion() {
        if (preferences.soundEffectsEnabledNow()) SoundEffectManager.playTaskCompletionSound(context)
        _showConfettiBurst.value = true
    }

    fun syncNow() {
        viewModelScope.launch { syncManager.syncNow() }
    }

    /** Completed vs total tasks for each of the last seven days, oldest first. */
    private fun runSafely(action: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                android.util.Log.e(TAG, "Task action failed: $action", e)
            }
        }
    }

    companion object {
        private const val TAG = "TaskViewModel"
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val PULSE_DEBOUNCE_MS = 300L
    }
}
