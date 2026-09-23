package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.TaskDao
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * Represents the UI state for the task list screen.
 */
sealed interface TaskUiState {
    data object Loading : TaskUiState
    data class Success(val tasks: List<TaskEntity>) : TaskUiState
    data class Error(val message: String) : TaskUiState
}

/**
 * ViewModel for managing CRUD operations on tasks using Kotlin Coroutines and Flow.
 * Connects directly to Room Database (TaskDao) for reactive real-time updates.
 *
 * Created by Mehran Sabzali - GMTask
 */
class TaskCrudViewModel(
    application: Application,
    private val taskDao: TaskDao = AppDatabase.getDatabase(application).taskDao()
) : AndroidViewModel(application) {

    // Filter and search query state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>("همه")
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    // 1. Reactive Flow of all tasks (ordered by completion, priority, due date)
    val allTasks: StateFlow<List<TaskEntity>> = taskDao.getAllTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // 2. Reactive Flow of all tasks sorted specifically by due date
    val tasksSortedByDate: StateFlow<List<TaskEntity>> = taskDao.getAllTasksSortedByDate()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // 3. Filtered tasks reactive Flow combining search query and category
    val filteredTasks: StateFlow<List<TaskEntity>> = combine(
        allTasks,
        _searchQuery,
        _selectedCategory
    ) { tasks, query, category ->
        tasks.filter { task ->
            val matchesQuery = query.isBlank() ||
                    task.title.contains(query, ignoreCase = true) ||
                    task.description.contains(query, ignoreCase = true) ||
                    task.dueDateJalali.contains(query)
            val matchesCategory = category.isNullOrBlank() || category == "همه" || task.category == category
            matchesQuery && matchesCategory
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // 4. Reactive UI State (Loading / Success / Error)
    val uiState: StateFlow<TaskUiState> = taskDao.getAllTasksSortedByDate()
        .map<List<TaskEntity>, TaskUiState> { taskList ->
            TaskUiState.Success(taskList)
        }
        .catch { throwable ->
            emit(TaskUiState.Error(throwable.localizedMessage ?: "خطا در بارگذاری وظایف"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TaskUiState.Loading
        )

    // ---------------------------------------------------------------------------------------------
    // CRUD Operations (Create, Read, Update, Delete) with Coroutines
    // ---------------------------------------------------------------------------------------------

    /**
     * CREATE: Inserts a new task entity into the Room database asynchronously.
     */
    fun insertTask(task: TaskEntity, onResult: ((Long) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val insertedId = taskDao.insertTask(task)
            onResult?.invoke(insertedId)
        }
    }

    /**
     * CREATE (Convenience): Helper to quickly add a new task with common default parameters.
     */
    fun addTask(
        title: String,
        dueDateJalali: String,
        dueTime: String? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        category: String = "کاری",
        description: String = "",
        hasAlarm: Boolean = false,
        recurrence: TaskRecurrence = TaskRecurrence.NONE,
        onResult: ((Long) -> Unit)? = null
    ) {
        val newTask = TaskEntity(
            title = title.trim(),
            description = description.trim(),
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
     * READ: Retrieves a specific task by its unique ID.
     */
    fun getTaskById(id: Long, onResult: (TaskEntity?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val task = taskDao.getTaskById(id)
            onResult(task)
        }
    }

    /**
     * READ (Flow): Streams tasks for a specific Jalali date.
     */
    fun getTasksByDate(dateJalali: String): Flow<List<TaskEntity>> {
        return taskDao.getTasksByDate(dateJalali)
    }

    /**
     * UPDATE: Updates an existing task entity in the Room database.
     */
    fun updateTask(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            taskDao.updateTask(task)
        }
    }

    /**
     * UPDATE: Toggles the completion status of a task and updates completedTimestamp.
     */
    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = task.copy(
                isCompleted = !task.isCompleted,
                completedTimestamp = if (!task.isCompleted) System.currentTimeMillis() else null
            )
            taskDao.updateTask(updated)
        }
    }

    /**
     * UPDATE: Toggles completion for a task given only its ID and desired status.
     */
    fun toggleTaskCompletionById(id: Long, isCompleted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = taskDao.getTaskById(id)
            if (existing != null) {
                val updated = existing.copy(
                    isCompleted = isCompleted,
                    completedTimestamp = if (isCompleted) System.currentTimeMillis() else null
                )
                taskDao.updateTask(updated)
            }
        }
    }

    /**
     * DELETE: Deletes an existing task entity from the Room database.
     */
    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            taskDao.deleteTask(task)
        }
    }

    /**
     * DELETE: Deletes a task by its ID.
     */
    fun deleteTaskById(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            taskDao.deleteTaskById(id)
        }
    }

    /**
     * DELETE: Deletes all tasks from the database (e.g. data reset).
     */
    fun deleteAllTasks() {
        viewModelScope.launch(Dispatchers.IO) {
            taskDao.deleteAllTasks()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // UI Filter & Search Actions
    // ---------------------------------------------------------------------------------------------

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategory(category: String?) {
        _selectedCategory.value = category
    }
}
