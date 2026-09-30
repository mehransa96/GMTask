package com.example.ui

import androidx.annotation.StringRes
import com.example.R

import com.example.util.UserMessages
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calendar.JalaliCalendar
import com.example.AppContainer
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.TaskRepository
import com.example.data.TaskSortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * Detailed statistics reflecting current task workload and completion metrics.
 */
data class TaskStatistics(
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val pendingCount: Int = 0,
    val overdueCount: Int = 0,
    val todayPendingCount: Int = 0,
    val highPriorityPendingCount: Int = 0,
    val completionPercentage: Float = 0f
)

/**
 * Represents the UI state for the task list and management screen.
 */
sealed interface TaskUiState {
    data object Loading : TaskUiState

    data class Success(
        val tasks: List<TaskEntity>,
        val allTasks: List<TaskEntity>,
        val categories: List<String>,
        val statistics: TaskStatistics,
        val searchQuery: String,
        val selectedCategory: String?,
        val selectedStatus: TaskStatusFilter,
        val sortOrder: TaskSortOrder,
        val selectedTask: TaskEntity? = null,
        val isOperationInProgress: Boolean = false
    ) : TaskUiState

    data class Error(val message: String) : TaskUiState
}

/**
 * Single-shot UI events emitted by [TaskCrudViewModel] to communicate transient messages
 * such as snackbars with undo actions, notifications, and navigation triggers.
 */
sealed interface TaskUiEvent {
    data class ShowSnackbar(
        val message: String,
        val actionLabel: String? = null,
        val onAction: (() -> Unit)? = null
    ) : TaskUiEvent

    data class TaskCreated(val taskId: Long, val title: String) : TaskUiEvent
    data class TaskUpdated(val taskId: Long, val title: String) : TaskUiEvent
    data class TaskDeleted(val task: TaskEntity) : TaskUiEvent
    data class TaskCompleted(val task: TaskEntity, val isCompleted: Boolean) : TaskUiEvent
    data class Error(val message: String) : TaskUiEvent
}

/**
 * ViewModel for managing task state, executing robust CRUD operations,
 * providing reactive data streams to the Compose UI layer, and supporting
 * undo-delete, filtering, sorting, and workload analytics.
 *
 * Implements MVVM best practices with Kotlin Coroutines, StateFlow, and Room.
 *
 * Created by Mehran Sabzali - GMTask
 */
// @JvmOverloads generates the (Application) constructor that the default ViewModel factory looks
// up by reflection. Without it the app crashed on launch ("Cannot create an instance of class
// TaskCrudViewModel"); only a device run can reveal this, see AppSmokeTest / ViewModelFactoryTest.
class TaskCrudViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: TaskRepository = AppContainer.from(application).taskRepository
) : AndroidViewModel(application) {

    /** User-facing copy comes from resources (translations, no literals in logic). */
    private fun text(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    // ---------------------------------------------------------------------------------------------
    // UI Event Channel for single-shot events (e.g. snackbars, toasts, undo actions)
    // ---------------------------------------------------------------------------------------------
    private val _uiEvents = Channel<TaskUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<TaskUiEvent> = _uiEvents.receiveAsFlow()

    // ---------------------------------------------------------------------------------------------
    // Filtering, Search, Sorting, and Selected Task State
    // ---------------------------------------------------------------------------------------------
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>("همه")
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _selectedStatus = MutableStateFlow(TaskStatusFilter.ALL)
    val selectedStatus: StateFlow<TaskStatusFilter> = _selectedStatus.asStateFlow()

    private val _sortOrder = MutableStateFlow(TaskSortOrder.DEFAULT)
    val sortOrder: StateFlow<TaskSortOrder> = _sortOrder.asStateFlow()

    private val _selectedTask = MutableStateFlow<TaskEntity?>(null)
    val selectedTask: StateFlow<TaskEntity?> = _selectedTask.asStateFlow()

    private val _isOperationInProgress = MutableStateFlow(false)
    val isOperationInProgress: StateFlow<Boolean> = _isOperationInProgress.asStateFlow()

    // Last deleted task for Undo action
    private var lastDeletedTask: TaskEntity? = null

    // ---------------------------------------------------------------------------------------------
    // Reactive Data Streams from Room
    // ---------------------------------------------------------------------------------------------

    /**
     * Complete list of all tasks ordered by completion status, priority, and date.
     */
    val allTasks: StateFlow<List<TaskEntity>> = repository.getAllTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    /**
     * All tasks sorted strictly by due date.
     */
    val tasksSortedByDate: StateFlow<List<TaskEntity>> = repository.getAllTasksSortedByDate()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    /**
     * Reactive list of distinct categories currently present in database.
     */
    val allCategories: StateFlow<List<String>> = repository.getAllCategories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    /**
     * Real-time computed workload statistics.
     */
    val statistics: StateFlow<TaskStatistics> = allTasks.map { tasks ->
        calculateStatistics(tasks)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TaskStatistics()
    )

    /**
     * Filtered and sorted tasks reactive flow combining allTasks, searchQuery, selectedCategory,
     * statusFilter, and sortOrder.
     */
    val filteredTasks: StateFlow<List<TaskEntity>> = combine(
        allTasks,
        _searchQuery,
        _selectedCategory,
        _selectedStatus,
        _sortOrder
    ) { tasks, query, category, status, order ->
        val filtered = tasks.filter { task ->
            val matchesQuery = query.isBlank() ||
                    PersianText.matchesSearch(task.title, query) ||
                    PersianText.matchesSearch(task.description, query) ||
                    PersianText.matchesSearch(task.dueDateJalali, query) ||
                    (task.dueTime?.let { PersianText.matchesSearch(it, query) } == true)

            val matchesCategory = category.isNullOrBlank() || category == "همه" || task.category == category

            val matchesStatus = when (status) {
                TaskStatusFilter.ALL -> true
                TaskStatusFilter.PENDING -> !task.isCompleted
                TaskStatusFilter.COMPLETED -> task.isCompleted
            }

            matchesQuery && matchesCategory && matchesStatus
        }

        applySorting(filtered, order)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    /**
     * Consolidated UI state for the Compose layer.
     */
    val uiState: StateFlow<TaskUiState> = combine(
        filteredTasks,
        allTasks,
        allCategories,
        statistics,
        _searchQuery,
        _selectedCategory,
        _selectedStatus,
        _sortOrder,
        _selectedTask,
        _isOperationInProgress
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        TaskUiState.Success(
            tasks = args[0] as List<TaskEntity>,
            allTasks = args[1] as List<TaskEntity>,
            categories = args[2] as List<String>,
            statistics = args[3] as TaskStatistics,
            searchQuery = args[4] as String,
            selectedCategory = args[5] as String?,
            selectedStatus = args[6] as TaskStatusFilter,
            sortOrder = args[7] as TaskSortOrder,
            selectedTask = args[8] as TaskEntity?,
            isOperationInProgress = args[9] as Boolean
        ) as TaskUiState
    }.catch { throwable ->
        emit(TaskUiState.Error(UserMessages.of(throwable, text(R.string.task_crud_view_model_01))))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TaskUiState.Loading
    )

    // ---------------------------------------------------------------------------------------------
    // CRUD Operations (Create, Read, Update, Delete)
    // ---------------------------------------------------------------------------------------------

    /**
     * CREATE: Validates and inserts a new task entity into the database.
     */
    fun insertTask(task: TaskEntity, onResult: ((Long) -> Unit)? = null) {
        val cleanTitle = task.title.trim()
        if (cleanTitle.isBlank()) {
            emitEvent(TaskUiEvent.Error(text(R.string.task_crud_view_model_02)))
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _isOperationInProgress.value = true
            try {
                val preparedTask = task.copy(
                    title = cleanTitle,
                    description = task.description.trim(),
                    createdAt = if (task.createdAt > 0) task.createdAt else System.currentTimeMillis()
                )
                val newId = repository.insertTask(preparedTask)
                onResult?.invoke(newId)
                emitEvent(TaskUiEvent.TaskCreated(newId, preparedTask.title))
                emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_03, preparedTask.title)))
            } catch (e: Exception) {
                android.util.Log.w("TaskCrudViewModel", "insert failed", e)
                emitEvent(TaskUiEvent.Error(text(R.string.task_crud_view_model_04)))
            } finally {
                _isOperationInProgress.value = false
            }
        }
    }

    /**
     * CREATE (Convenience): Helper to quickly add a new task with common default parameters.
     */
    fun addTask(
        title: String,
        dueDateJalali: String = JalaliCalendar.now().formatNumeric(false),
        dueTime: String? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        category: String = "کاری",
        description: String = "",
        hasAlarm: Boolean = false,
        recurrence: TaskRecurrence = TaskRecurrence.NONE,
        onResult: ((Long) -> Unit)? = null
    ) {
        val newTask = TaskEntity(
            title = title,
            description = description,
            category = category,
            priority = priority,
            dueDateJalali = dueDateJalali,
            dueTime = dueTime,
            hasAlarm = hasAlarm,
            recurrence = recurrence,
            createdAt = System.currentTimeMillis()
        )
        insertTask(newTask, onResult)
    }

    /**
     * CREATE (Quick Add): Streamlined quick addition of a task for rapid capture.
     */
    fun quickAddTask(title: String, category: String = "کاری") {
        if (title.isBlank()) return
        addTask(
            title = title.trim(),
            category = category,
            dueDateJalali = JalaliCalendar.now().formatNumeric(false),
            priority = TaskPriority.MEDIUM
        )
    }

    /**
     * READ: Retrieves a specific task by its unique ID.
     */
    fun getTaskById(id: Long, onResult: (TaskEntity?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val task = repository.getTaskById(id)
            onResult(task)
        }
    }

    /**
     * READ (Flow): Streams tasks for a specific Jalali date.
     */
    fun getTasksByDate(dateJalali: String): Flow<List<TaskEntity>> {
        return repository.getTasksByDate(dateJalali)
    }

    /**
     * READ: Selects a task for viewing/editing in the UI.
     */
    fun selectTask(task: TaskEntity?) {
        _selectedTask.value = task
    }

    fun selectTaskById(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val task = repository.getTaskById(id)
            _selectedTask.value = task
        }
    }

    fun clearSelectedTask() {
        _selectedTask.value = null
    }

    /**
     * UPDATE: Updates an existing task entity in the Room database.
     */
    fun updateTask(task: TaskEntity, onResult: ((Boolean) -> Unit)? = null) {
        val cleanTitle = task.title.trim()
        if (cleanTitle.isBlank()) {
            emitEvent(TaskUiEvent.Error(text(R.string.task_crud_view_model_05)))
            onResult?.invoke(false)
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _isOperationInProgress.value = true
            try {
                val prepared = task.copy(
                    title = cleanTitle,
                    description = task.description.trim()
                )
                repository.updateTask(prepared)
                if (_selectedTask.value?.id == task.id) {
                    _selectedTask.value = prepared
                }
                onResult?.invoke(true)
                emitEvent(TaskUiEvent.TaskUpdated(task.id, task.title))
                emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_06, task.title)))
            } catch (e: Exception) {
                android.util.Log.w("TaskCrudViewModel", "update failed", e)
                emitEvent(TaskUiEvent.Error(text(R.string.task_crud_view_model_07)))
                onResult?.invoke(false)
            } finally {
                _isOperationInProgress.value = false
            }
        }
    }

    /**
     * UPDATE: Toggles the completion status of a task and manages recurrence.
     */
    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextState = !task.isCompleted
            val nextOccurrence = repository.setTaskCompleted(task, nextState)
            if (nextOccurrence != null) {
                val label = JalaliDate.toPersianDigits(nextOccurrence.dueDateJalali)
                emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_08, label)))
            }
            emitEvent(TaskUiEvent.TaskCompleted(task.copy(isCompleted = nextState), nextState))
        }
    }

    /**
     * UPDATE: Toggles completion for a task given only its ID and desired status.
     */
    fun toggleTaskCompletionById(id: Long, isCompleted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getTaskById(id)
            if (existing != null && existing.isCompleted != isCompleted) {
                repository.setTaskCompleted(existing, isCompleted)
                emitEvent(TaskUiEvent.TaskCompleted(existing.copy(isCompleted = isCompleted), isCompleted))
            }
        }
    }

    /**
     * UPDATE: Updates priority of a specific task.
     */
    fun updateTaskPriority(id: Long, priority: TaskPriority) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getTaskById(id)
            if (existing != null) {
                val updated = existing.copy(priority = priority)
                repository.updateTask(updated)
                emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_09, priority.titleFa)))
            }
        }
    }

    /**
     * UPDATE: Updates due date and time of a specific task.
     */
    fun updateTaskDueDate(id: Long, dueDateJalali: String, dueTime: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getTaskById(id)
            if (existing != null) {
                val updated = existing.copy(dueDateJalali = dueDateJalali, dueTime = dueTime)
                repository.updateTask(updated)
                emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_10)))
            }
        }
    }

    /**
     * UPDATE: Batch updates completion status for multiple tasks.
     */
    fun batchSetCompleted(tasks: List<TaskEntity>, isCompleted: Boolean) {
        if (tasks.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.setTasksCompleted(tasks.filter { it.isCompleted != isCompleted }, isCompleted)
            emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_11, tasks.size)))
        }
    }

    /**
     * DELETE: Deletes an existing task entity with Undo support.
     */
    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            lastDeletedTask = task
            repository.deleteTask(task)
            if (_selectedTask.value?.id == task.id) {
                _selectedTask.value = null
            }
            emitEvent(TaskUiEvent.TaskDeleted(task))
            emitEvent(
                TaskUiEvent.ShowSnackbar(
                    message = text(R.string.task_crud_view_model_12, task.title),
                    actionLabel = text(R.string.task_crud_view_model_13),
                    onAction = { undoLastDeletedTask() }
                )
            )
        }
    }

    /**
     * DELETE: Deletes a task by its unique ID.
     */
    fun deleteTaskById(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val task = repository.getTaskById(id)
            if (task != null) {
                deleteTask(task)
            } else {
                repository.deleteTaskById(id)
            }
        }
    }

    /**
     * DELETE: Deletes multiple tasks at once.
     */
    fun batchDeleteTasks(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTasks(tasks)
            emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_14, tasks.size)))
        }
    }

    /**
     * DELETE: Clears all completed tasks.
     */
    fun clearCompletedTasks() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repository.deleteCompletedTasks()
            if (count > 0) {
                emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_15, count)))
            }
        }
    }

    /**
     * DELETE: Deletes all tasks from the database (full reset).
     */
    fun deleteAllTasks() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAllTasks()
            emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_16)))
        }
    }

    /**
     * UNDO: Restores the most recently deleted task.
     */
    fun undoLastDeletedTask() {
        val taskToRestore = lastDeletedTask ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val restoredId = repository.insertTask(taskToRestore.copy(id = 0))
            lastDeletedTask = null
            emitEvent(TaskUiEvent.ShowSnackbar(text(R.string.task_crud_view_model_17, taskToRestore.title)))
            emitEvent(TaskUiEvent.TaskCreated(restoredId, taskToRestore.title))
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Filtering, Search, & Sorting Actions
    // ---------------------------------------------------------------------------------------------

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun setStatusFilter(status: TaskStatusFilter) {
        _selectedStatus.value = status
    }

    fun setSortOrder(order: TaskSortOrder) {
        _sortOrder.value = order
    }

    fun resetFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = "همه"
        _selectedStatus.value = TaskStatusFilter.ALL
        _sortOrder.value = TaskSortOrder.DEFAULT
    }

    // ---------------------------------------------------------------------------------------------
    // Private Helpers
    // ---------------------------------------------------------------------------------------------

    private fun emitEvent(event: TaskUiEvent) {
        viewModelScope.launch {
            _uiEvents.send(event)
        }
    }

    private fun applySorting(tasks: List<TaskEntity>, order: TaskSortOrder): List<TaskEntity> {
        return when (order) {
            TaskSortOrder.DEFAULT -> tasks.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.priority }
                    .thenBy { it.dueDateJalali }
                    .thenBy { it.dueTime ?: "99:99" }
            )
            TaskSortOrder.PRIORITY -> tasks.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.priority }
                    .thenBy { it.dueDateJalali }
            )
            TaskSortOrder.TIME -> tasks.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.dueDateJalali }
                    .thenBy { it.dueTime ?: "99:99" }
                    .thenByDescending { it.priority }
            )
            TaskSortOrder.CATEGORY -> tasks.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.category }
                    .thenByDescending { it.priority }
            )
        }
    }

    private fun calculateStatistics(tasks: List<TaskEntity>): TaskStatistics {
        if (tasks.isEmpty()) return TaskStatistics()

        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(false)
        val total = tasks.size
        val completed = tasks.count { it.isCompleted }
        val pending = total - completed
        val overdue = tasks.count { task -> !task.isCompleted && (JalaliDate.parse(task.dueDateJalali)?.let { it < today } ?: false) }
        val todayPending = tasks.count { !it.isCompleted && it.dueDateJalali == todayStr }
        val highPriorityPending = tasks.count {
            !it.isCompleted && (it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT)
        }
        val percentage = if (total > 0) (completed.toFloat() / total.toFloat()) * 100f else 0f

        return TaskStatistics(
            totalCount = total,
            completedCount = completed,
            pendingCount = pending,
            overdueCount = overdue,
            todayPendingCount = todayPending,
            highPriorityPendingCount = highPriorityPending,
            completionPercentage = percentage
        )
    }
}
