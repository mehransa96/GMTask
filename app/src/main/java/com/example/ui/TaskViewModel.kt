package com.example.ui

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.*
import com.example.ui.components.DayProgressData
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class TaskStatusFilter(val titleFa: String) {
    ALL("همه"),
    PENDING("در انتظار"),
    COMPLETED("انجام‌شده")
}

val Context.dataStore by preferencesDataStore(name = "settings_pref")

class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TaskRepository
    private val context = application.applicationContext

    private val KEY_DARK_THEME = booleanPreferencesKey("pref_dark_theme")
    private val KEY_TWO_COLUMN = booleanPreferencesKey("pref_two_column")
    private val KEY_FONT_SCALE = floatPreferencesKey("pref_font_scale")
    private val KEY_BIOMETRIC_LOCK = booleanPreferencesKey("pref_biometric_lock")
    private val KEY_SOUND_EFFECT = booleanPreferencesKey("pref_sound_effect")

    val isDarkTheme: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_DARK_THEME] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isTwoColumnLayout: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_TWO_COLUMN] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val fontScale: StateFlow<Float> = context.dataStore.data
        .map { it[KEY_FONT_SCALE] ?: 1.0f }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val isBiometricLockEnabled: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_BIOMETRIC_LOCK] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isSoundEffectEnabled: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_SOUND_EFFECT] ?: true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _currentTab = MutableStateFlow(MainTab.TASKS)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _selectedDate = MutableStateFlow(JalaliCalendar.now())
    val selectedDate: StateFlow<JalaliDate> = _selectedDate.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<String?>("همه")
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

    private val _selectedStatusFilter = MutableStateFlow(TaskStatusFilter.ALL)
    val selectedStatusFilter: StateFlow<TaskStatusFilter> = _selectedStatusFilter.asStateFlow()

    // Lottie Celebrations State
    private val _showConfettiBurst = MutableStateFlow(false)
    val showConfettiBurst: StateFlow<Boolean> = _showConfettiBurst.asStateFlow()

    private val _showAllDoneCelebration = MutableStateFlow(false)
    val showAllDoneCelebration: StateFlow<Boolean> = _showAllDoneCelebration.asStateFlow()

    val allTasks: StateFlow<List<TaskEntity>>
    val todayTasks: StateFlow<List<TaskEntity>>
    val todayPendingCount: StateFlow<Int>
    val totalPendingCount: StateFlow<Int>
    val allNotes: StateFlow<List<NoteEntity>>
    val todayNote: StateFlow<NoteEntity?>
    val selectedDateTasks: StateFlow<List<TaskEntity>>
    val selectedDateNote: StateFlow<NoteEntity?>

    private val _noteSearchQuery = MutableStateFlow("")
    val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(context)
        repository = TaskRepository(context, db.taskDao(), db.noteDao())

        allTasks = repository.getAllTasks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allNotes = repository.getAllNotes()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        val todayStr = JalaliCalendar.now().formatNumeric(false)
        todayTasks = repository.getTasksByDate(todayStr)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        todayPendingCount = todayTasks.map { tasks -> tasks.count { !it.isCompleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

        totalPendingCount = allTasks.map { tasks -> tasks.count { !it.isCompleted } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

        todayNote = repository.getNoteByDate(todayStr)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        selectedDateTasks = _selectedDate.flatMapLatest { date ->
            repository.getTasksByDate(date.formatNumeric(false))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        selectedDateNote = _selectedDate.flatMapLatest { date ->
            repository.getNoteByDate(date.formatNumeric(false))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    }

    fun setStatusFilter(filter: TaskStatusFilter) {
        _selectedStatusFilter.value = filter
    }

    fun setAppUnlocked(unlocked: Boolean) {
        _isAppUnlocked.value = unlocked
    }

    fun setTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun setSelectedDate(date: JalaliDate) {
        _selectedDate.value = date
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(category: String?) {
        _selectedCategoryFilter.value = category
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_DARK_THEME] = enabled }
        }
    }

    fun setTwoColumnLayout(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_TWO_COLUMN] = enabled }
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_FONT_SCALE] = scale }
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_BIOMETRIC_LOCK] = enabled }
        }
    }

    fun setSoundEffectEnabled(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_SOUND_EFFECT] = enabled }
        }
    }

    fun dismissConfettiBurst() {
        _showConfettiBurst.value = false
    }

    fun dismissAllDoneCelebration() {
        _showAllDoneCelebration.value = false
    }

    fun toggleTaskCompletion(task: TaskEntity, isCompleted: Boolean) {
        viewModelScope.launch {
            val updated = task.copy(
                isCompleted = isCompleted,
                completedTimestamp = if (isCompleted) System.currentTimeMillis() else null
            )
            repository.updateTask(updated)

            if (isCompleted) {
                // Play subtle sound feedback if enabled
                if (isSoundEffectEnabled.value) {
                    com.example.util.SoundEffectManager.playTaskCompletionSound(context)
                }

                // Trigger quick confetti burst
                _showConfettiBurst.value = true

                // Check if all today's tasks are done
                val todayStr = JalaliCalendar.now().formatNumeric(false)
                if (task.dueDateJalali == todayStr) {
                    val currentToday = todayTasks.value
                    val willBePending = currentToday.count { it.id != task.id && !it.isCompleted }
                    if (willBePending == 0 && currentToday.isNotEmpty()) {
                        _showAllDoneCelebration.value = true
                    }
                }
            }
        }
    }

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            if (task.id == 0L) {
                repository.insertTask(task)
            } else {
                repository.updateTask(task)
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
        }
    }

    fun batchDeleteTasks(tasks: List<TaskEntity>) {
        viewModelScope.launch {
            repository.deleteTasks(tasks)
        }
    }

    fun batchSetCompleted(tasks: List<TaskEntity>, isCompleted: Boolean) {
        viewModelScope.launch {
            val updated = tasks.map {
                it.copy(
                    isCompleted = isCompleted,
                    completedTimestamp = if (isCompleted) System.currentTimeMillis() else null
                )
            }
            repository.updateTasks(updated)

            if (isCompleted) {
                if (isSoundEffectEnabled.value) {
                    com.example.util.SoundEffectManager.playTaskCompletionSound(context)
                }
                _showConfettiBurst.value = true
            }
        }
    }

    fun setNoteSearchQuery(query: String) {
        _noteSearchQuery.value = query
    }

    fun saveDailyNote(date: String, content: String) {
        viewModelScope.launch {
            if (content.isBlank()) {
                repository.deleteNoteByDate(date)
            } else {
                repository.saveNote(NoteEntity(dateJalali = date, content = content, updatedAt = System.currentTimeMillis()))
            }
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    fun deleteNoteById(id: Long) {
        viewModelScope.launch {
            repository.deleteNoteById(id)
        }
    }

    fun getWeeklyReportData(): List<DayProgressData> {
        val today = JalaliCalendar.now()
        val list = mutableListOf<DayProgressData>()
        val all = allTasks.value

        for (i in 6 downTo 0) {
            val d = today.plusDays(-i)
            val dateStr = d.formatNumeric(false)
            val tasksOnDay = all.filter { it.dueDateJalali == dateStr }
            val completed = tasksOnDay.count { it.isCompleted }
            val weekDayName = when (JalaliCalendar.getDayOfWeek(d.year, d.month, d.day)) {
                0 -> "ش"
                1 -> "ی"
                2 -> "د"
                3 -> "س"
                4 -> "چ"
                5 -> "پ"
                6 -> "ج"
                else -> ""
            }
            list.add(DayProgressData(weekDayName, completed, tasksOnDay.size))
        }
        return list
    }

    suspend fun exportTasksToJson(): String {
        val tasks = repository.getAllTasksSync()
        return com.example.util.TaskBackupManager.exportTasksToJson(tasks)
    }

    suspend fun importTasksFromJson(jsonString: String, replaceExisting: Boolean): Result<Int> {
        return try {
            val parsedTasks = com.example.util.TaskBackupManager.parseTasksFromJson(jsonString, resetIdsForImport = !replaceExisting)
            if (parsedTasks.isEmpty()) {
                Result.failure(Exception("هیچ وظیفه‌ای در فایل برای وارد کردن یافت نشد."))
            } else {
                if (replaceExisting) {
                    repository.replaceAllTasks(parsedTasks)
                } else {
                    repository.importTasks(parsedTasks)
                }
                Result.success(parsedTasks.size)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
