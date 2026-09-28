package com.example.ui

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.*
import com.example.ai.*
import com.example.sync.FirebaseSyncManager
import com.example.sync.SyncState
import com.example.sync.SyncStatus
import com.example.ui.components.DayProgressData
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONObject

enum class TaskStatusFilter(val titleFa: String) {
    ALL("همه"),
    PENDING("در انتظار"),
    COMPLETED("انجام‌شده")
}

val Context.dataStore by preferencesDataStore(name = "settings_pref")

class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TaskRepository
    private val aiSettingsRepository: AiSettingsRepository
    private val aiChatDao: AiChatDao
    private val aiMemoryDao: AiMemoryDao
    private val syncManager: FirebaseSyncManager
    private val context = application.applicationContext

    val syncStatus: StateFlow<SyncStatus>

    private val KEY_DARK_THEME = booleanPreferencesKey("pref_dark_theme")
    private val KEY_TWO_COLUMN = booleanPreferencesKey("pref_two_column")
    private val KEY_MINIMAL_MODE = booleanPreferencesKey("pref_minimal_mode")
    private val KEY_FONT_SCALE = floatPreferencesKey("pref_font_scale")
    private val KEY_BIOMETRIC_LOCK = booleanPreferencesKey("pref_biometric_lock")
    private val KEY_AUTO_LOCK_TIMEOUT = intPreferencesKey("pref_auto_lock_timeout_minutes")
    private val KEY_SECURE_SCREEN = booleanPreferencesKey("pref_secure_screen")
    private val KEY_SOUND_EFFECT = booleanPreferencesKey("pref_sound_effect")
    private val KEY_RECENT_VOICE_COMMANDS = stringPreferencesKey("pref_recent_voice_commands_json")
    private val KEY_NOTE_COLUMN_COUNT = intPreferencesKey("pref_note_column_count")
    private val KEY_FIRST_LAUNCH_AUTH_DONE = booleanPreferencesKey("pref_first_launch_auth_done")

    val aiConfig: StateFlow<AiRequestConfig>
    val allAiSettings: StateFlow<AllAiSettings>
    val aiMemories: StateFlow<List<AiUserMemoryEntity>>

    val isDarkTheme: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_DARK_THEME] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isTwoColumnLayout: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_TWO_COLUMN] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isMinimalMode: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_MINIMAL_MODE] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val noteColumnCount: StateFlow<Int> = context.dataStore.data
        .map { it[KEY_NOTE_COLUMN_COUNT] ?: 2 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2)

    val isFirstLaunchAuthDone: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_FIRST_LAUNCH_AUTH_DONE] ?: true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val fontScale: StateFlow<Float> = context.dataStore.data
        .map { it[KEY_FONT_SCALE] ?: 1.0f }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val isBiometricLockEnabled: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_BIOMETRIC_LOCK] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val autoLockTimeoutMinutes: StateFlow<Int> = context.dataStore.data
        .map { it[KEY_AUTO_LOCK_TIMEOUT] ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val isSecureScreenEnabled: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_SECURE_SCREEN] ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isSoundEffectEnabled: StateFlow<Boolean> = context.dataStore.data
        .map { it[KEY_SOUND_EFFECT] ?: true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val recentVoiceCommands: StateFlow<List<RecentVoiceCommand>> = context.dataStore.data
        .map { prefs ->
            val jsonStr = prefs[KEY_RECENT_VOICE_COMMANDS]
            if (!jsonStr.isNullOrBlank()) {
                val parsed = RecentVoiceCommand.listFromJsonString(jsonStr)
                if (parsed.isNotEmpty()) parsed else RecentVoiceCommand.getDefaultInitialCommands()
            } else {
                RecentVoiceCommand.getDefaultInitialCommands()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecentVoiceCommand.getDefaultInitialCommands())

    private val _isAppUnlocked = MutableStateFlow(true)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _currentTab = MutableStateFlow(MainTab.TASKS)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _selectedDate = MutableStateFlow(JalaliCalendar.now())
    val selectedDate: StateFlow<JalaliDate> = _selectedDate.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<String?>("همه")
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

    private val _taskSortOrder = MutableStateFlow(TaskSortOrder.DEFAULT)
    val taskSortOrder: StateFlow<TaskSortOrder> = _taskSortOrder.asStateFlow()

    fun setTaskSortOrder(sortOrder: TaskSortOrder) {
        _taskSortOrder.value = sortOrder
    }

    fun toggleCategorySorting() {
        _taskSortOrder.value = if (_taskSortOrder.value == TaskSortOrder.CATEGORY) {
            TaskSortOrder.DEFAULT
        } else {
            TaskSortOrder.CATEGORY
        }
    }

    private val _selectedStatusFilter = MutableStateFlow(TaskStatusFilter.ALL)
    val selectedStatusFilter: StateFlow<TaskStatusFilter> = _selectedStatusFilter.asStateFlow()

    private val _isFocusMode = MutableStateFlow(false)
    val isFocusMode: StateFlow<Boolean> = _isFocusMode.asStateFlow()

    // Pagination & Infinite Scrolling
    companion object {
        const val INITIAL_PAGE_SIZE = 20
        const val PAGE_INCREMENT = 20
    }

    private val _visibleTaskLimit = MutableStateFlow(INITIAL_PAGE_SIZE)
    val visibleTaskLimit: StateFlow<Int> = _visibleTaskLimit.asStateFlow()

    fun loadMoreTasks() {
        _visibleTaskLimit.update { it + PAGE_INCREMENT }
    }

    fun resetPagination() {
        _visibleTaskLimit.value = INITIAL_PAGE_SIZE
    }

    fun toggleFocusMode() {
        resetPagination()
        _isFocusMode.value = !_isFocusMode.value
    }

    fun setFocusMode(enabled: Boolean) {
        resetPagination()
        _isFocusMode.value = enabled
    }

    // Lottie Celebrations State
    private val _showConfettiBurst = MutableStateFlow(false)
    val showConfettiBurst: StateFlow<Boolean> = _showConfettiBurst.asStateFlow()

    private val _showAllDoneCelebration = MutableStateFlow(false)
    val showAllDoneCelebration: StateFlow<Boolean> = _showAllDoneCelebration.asStateFlow()

    val allTasks: StateFlow<List<TaskEntity>>
    val recurringTasks: StateFlow<List<TaskEntity>>
    val allCategories: StateFlow<List<String>>
    val tasksSortedByDate: StateFlow<List<TaskEntity>>
    val todayTasks: StateFlow<List<TaskEntity>>
    val todayPendingCount: StateFlow<Int>
    val totalPendingCount: StateFlow<Int>
    val allNotes: StateFlow<List<NoteEntity>>
    val todayNote: StateFlow<NoteEntity?>
    val selectedDateTasks: StateFlow<List<TaskEntity>>
    val selectedDateNote: StateFlow<NoteEntity?>

    private val _recurringNotification = MutableStateFlow<String?>(null)
    val recurringNotification: StateFlow<String?> = _recurringNotification.asStateFlow()

    fun dismissRecurringNotification() {
        _recurringNotification.value = null
    }

    private val _noteSearchQuery = MutableStateFlow("")
    val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

    private val _noteSelectedTag = MutableStateFlow<String?>(null)
    val noteSelectedTag: StateFlow<String?> = _noteSelectedTag.asStateFlow()

    private val _dailyPulse = MutableStateFlow<DailyPulse?>(null)
    val dailyPulse: StateFlow<DailyPulse?> = _dailyPulse.asStateFlow()

    private val _isDailyPulseLoading = MutableStateFlow(false)
    val isDailyPulseLoading: StateFlow<Boolean> = _isDailyPulseLoading.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(context)
        repository = TaskRepository(context, db.taskDao(), db.noteDao())
        syncManager = FirebaseSyncManager.getInstance(context, db.taskDao(), db.noteDao())
        syncStatus = syncManager.syncStatus
        aiChatDao = db.aiChatDao()
        aiMemoryDao = db.aiMemoryDao()
        aiSettingsRepository = AiSettingsRepository(context)

        aiConfig = aiSettingsRepository.aiConfigFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiRequestConfig())

        allAiSettings = aiSettingsRepository.allAiSettingsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AllAiSettings())

        aiMemories = aiMemoryDao.getAllMemories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allTasks = repository.getAllTasks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        recurringTasks = repository.getAllRecurringTasks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allCategories = repository.getAllCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        tasksSortedByDate = repository.getAllTasksSortedByDate()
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

        // Automatically observe task changes and compute/update the Daily Pulse
        viewModelScope.launch {
            allTasks.combine(todayTasks) { all, today -> Pair(all, today) }
                .collectLatest { (all, today) ->
                    calculateDailyPulse(all, today, allNotes.value)
                }
        }

        // Initialize default AI knowledge base & greeting in Room if first launch
        viewModelScope.launch {
            val existingMemories = aiMemoryDao.getAllMemoriesSync()
            if (existingMemories.isEmpty()) {
                val defaultMemories = listOf(
                    AiUserMemoryEntity(
                        memoryKey = "PROFILE",
                        titleFa = "هویت و ایمیل کاربر",
                        content = "نام: مهران | ایمیل: Mehran.sabzali96@gmail.com | نقش: مدیر ارشد پروژه و توسعه‌دهنده نرم‌افزار",
                        category = "هویت"
                    ),
                    AiUserMemoryEntity(
                        memoryKey = "WORK_STYLE",
                        titleFa = "سبک کاری و ترجیحات زمانی",
                        content = "علاقه‌مند به تکنیک پومودورو، دسته‌بندی با ماتریس آیزنهاور، اولویت‌بندی کارهای بحرانی در ساعات اوج صبح و حفظ تمرکز عمیق",
                        category = "سبک کار"
                    ),
                    AiUserMemoryEntity(
                        memoryKey = "COMMUNICATION",
                        titleFa = "سبک پاسخگویی منشی هوشمند",
                        content = "پاسخ‌ها به زبان فارسی ساختاریافته، رسمی و مؤدبانه، همراه با تیترهای مشخص، بولت‌پوینت‌های دقیق و استخراج خودکار تسک‌ها برای تقویم",
                        category = "شخصی‌سازی"
                    )
                )
                defaultMemories.forEach { aiMemoryDao.insertOrUpdateMemory(it) }
            }

            val existingMessages = aiChatDao.getAllMessagesSync()
            if (existingMessages.isEmpty()) {
                initSecretaryGreetingIfNeeded()
            }
        }
    }

    fun refreshDailyPulse() {
        viewModelScope.launch {
            calculateDailyPulse(allTasks.value, todayTasks.value, allNotes.value)
        }
    }

    private suspend fun calculateDailyPulse(
        all: List<TaskEntity>,
        today: List<TaskEntity>,
        notes: List<NoteEntity>
    ) {
        _isDailyPulseLoading.value = true
        try {
            val pulse = GeminiAiAssistant.generateDailyPulse(all, today, notes)
            _dailyPulse.value = pulse
        } catch (e: Exception) {
            // Silently retain last known pulse or fallback
        } finally {
            _isDailyPulseLoading.value = false
        }
    }

    fun setStatusFilter(filter: TaskStatusFilter) {
        resetPagination()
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
        resetPagination()
        _searchQuery.value = query
    }

    fun setCategoryFilter(category: String?) {
        resetPagination()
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

    fun setMinimalMode(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_MINIMAL_MODE] = enabled }
        }
    }

    fun toggleMinimalMode() {
        setMinimalMode(!isMinimalMode.value)
    }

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
     * Uses Gemini AI to analyze free-form user input and automatically create
     * a task with appropriate priority, Jalali date, time, and category.
     */
    fun createTaskWithGemini(
        userInput: String,
        onSuccess: ((TaskEntity) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val cleanInput = userInput.trim()
        if (cleanInput.isBlank()) return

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
                    description = suggestion.reasoning,
                    isCompleted = false
                )
                val newId = repository.insertTask(newTask)
                val savedTask = newTask.copy(id = newId)
                syncManager.pushTaskToCloud(savedTask)

                _lastAiCreatedTask.value = savedTask
                val timeLabel = savedTask.dueTime?.let { "ساعت $it" } ?: ""
                _aiCreationFeedback.value = "تسک «${savedTask.title}» با اولویت ${savedTask.priority.titleFa} برای ${savedTask.dueDateJalali} $timeLabel با هوش مصنوعی جمینای ایجاد شد ✨"

                addRecentVoiceCommand(cleanInput, savedTask.category)
                onSuccess?.invoke(savedTask)
            } catch (e: Exception) {
                val todayStr = JalaliCalendar.now().formatNumeric(false)
                val fallbackTask = TaskEntity(
                    title = cleanInput,
                    dueDateJalali = todayStr,
                    priority = TaskPriority.MEDIUM,
                    category = "عمومی",
                    isCompleted = false
                )
                val id = repository.insertTask(fallbackTask)
                val saved = fallbackTask.copy(id = id)
                syncManager.pushTaskToCloud(saved)
                _lastAiCreatedTask.value = saved
                _aiCreationFeedback.value = "تسک «${saved.title}» ایجاد شد."
                onError?.invoke(e.localizedMessage ?: "خطا در تحلیل هوش مصنوعی")
            } finally {
                _isAiTaskCreating.value = false
            }
        }
    }

    fun quickAddTask(title: String, category: String = "کاری") {
        if (title.isBlank()) return
        val todayStr = JalaliCalendar.now().formatNumeric(false)
        val newTask = TaskEntity(
            title = title.trim(),
            dueDateJalali = todayStr,
            priority = TaskPriority.MEDIUM,
            category = category,
            isCompleted = false
        )
        saveTask(newTask)
    }

    fun setNoteColumnCount(count: Int) {
        viewModelScope.launch {
            val validCount = count.coerceIn(1, 3)
            context.dataStore.edit { it[KEY_NOTE_COLUMN_COUNT] = validCount }
        }
    }

    fun setFirstLaunchAuthDone(done: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_FIRST_LAUNCH_AUTH_DONE] = done }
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
            if (!enabled) {
                _isAppUnlocked.value = true
            }
        }
    }

    fun setAutoLockTimeoutMinutes(minutes: Int) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_AUTO_LOCK_TIMEOUT] = minutes }
        }
    }

    fun setSecureScreenEnabled(enabled: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { it[KEY_SECURE_SCREEN] = enabled }
        }
    }

    fun lockAppNow() {
        _isAppUnlocked.value = false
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
            syncManager.pushTaskToCloud(updated)

            if (isCompleted) {
                // Play subtle sound feedback if enabled
                if (isSoundEffectEnabled.value) {
                    com.example.util.SoundEffectManager.playTaskCompletionSound(context)
                }

                // Trigger quick confetti burst
                _showConfettiBurst.value = true

                // Check and trigger recurrence logic: spawn next occurrence in Room
                if (task.recurrence != TaskRecurrence.NONE) {
                    val nextTask = repository.handleRecurringTaskCompletion(updated)
                    if (nextTask != null) {
                        syncManager.pushTaskToCloud(nextTask)
                        _recurringNotification.value = "تکرار بعدی این وظیفه برای تاریخ ${nextTask.dueDateJalali} ثبت شد 🔁"
                    }
                }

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

    fun deleteTaskWithSeriesOption(task: TaskEntity, deleteEntireSeries: Boolean) {
        viewModelScope.launch {
            if (deleteEntireSeries && task.recurrence != TaskRecurrence.NONE) {
                val rootParentId = task.parentRecurringTaskId ?: task.id
                val series = repository.getRecurringSeriesSync(rootParentId)
                repository.deleteRecurringSeries(rootParentId)
                series.forEach { syncManager.deleteTaskFromCloud(it.id) }
            } else {
                deleteTask(task)
            }
        }
    }

    fun insertTask(task: TaskEntity, onResult: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                val id = repository.insertTask(task)
                val insertedTask = task.copy(id = id)
                syncManager.pushTaskToCloud(insertedTask)
                onResult?.invoke(id)
            } catch (e: Exception) {
                android.util.Log.e("TaskViewModel", "Failed to insert task", e)
            }
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            try {
                repository.updateTask(task)
                syncManager.pushTaskToCloud(task)
            } catch (e: Exception) {
                android.util.Log.e("TaskViewModel", "Failed to update task", e)
            }
        }
    }

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            try {
                if (task.id == 0L) {
                    val id = repository.insertTask(task)
                    syncManager.pushTaskToCloud(task.copy(id = id))
                } else {
                    repository.updateTask(task)
                    syncManager.pushTaskToCloud(task)
                }
            } catch (e: Exception) {
                android.util.Log.e("TaskViewModel", "Failed to save task", e)
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            try {
                repository.deleteTask(task)
                syncManager.deleteTaskFromCloud(task.id)
            } catch (e: Exception) {
                android.util.Log.e("TaskViewModel", "Failed to delete task", e)
            }
        }
    }

    fun deleteTaskById(id: Long) {
        viewModelScope.launch {
            try {
                repository.deleteTaskById(id)
                syncManager.deleteTaskFromCloud(id)
            } catch (e: Exception) {
                android.util.Log.e("TaskViewModel", "Failed to delete task by id", e)
            }
        }
    }

    fun batchDeleteTasks(tasks: List<TaskEntity>) {
        viewModelScope.launch {
            repository.deleteTasks(tasks)
            tasks.forEach { syncManager.deleteTaskFromCloud(it.id) }
        }
    }

    // =============================================================================================
    // CLOUD SYNCHRONIZATION & BACKUP (FIREBASE FIRESTORE)
    // =============================================================================================

    fun syncNow() {
        viewModelScope.launch {
            syncManager.syncNow()
        }
    }

    fun backupToCloud(onComplete: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val result = syncManager.backupToCloud()
            if (result.isSuccess) {
                onComplete?.invoke(true, "پشتیبان‌گیری ابری با موفقیت انجام شد.")
            } else {
                onComplete?.invoke(false, result.exceptionOrNull()?.localizedMessage ?: "خطا در ارتباط با سرور ابری")
            }
        }
    }

    fun restoreFromCloud(onComplete: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val result = syncManager.restoreFromCloud()
            if (result.isSuccess) {
                onComplete?.invoke(true, "اطلاعات با موفقیت از فضای ابری بازیابی شد.")
            } else {
                onComplete?.invoke(false, result.exceptionOrNull()?.localizedMessage ?: "خطا در بازیابی اطلاعات")
            }
        }
    }

    fun setSyncCode(newCode: String) {
        viewModelScope.launch {
            syncManager.setSyncCode(newCode)
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            syncManager.setAutoSyncEnabled(enabled)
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

    fun setNoteSelectedTag(tag: String?) {
        _noteSelectedTag.value = tag
    }

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch {
            if (note.content.isBlank() && note.title.isBlank()) {
                repository.deleteNote(note)
            } else {
                repository.saveNote(note.copy(updatedAt = System.currentTimeMillis()))
            }
        }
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

    // --- Secretary / Smart Assistant Chat State (Backed by Room Database) ---
    val secretaryMessages: StateFlow<List<AssistantChatMessage>> by lazy {
        aiChatDao.getAllMessages()
            .map { entities ->
                entities.map { entity ->
                    val suggestedTask = entity.suggestedTaskJson?.let { jsonStr ->
                        try {
                            val json = JSONObject(jsonStr)
                            TaskEntity(
                                title = json.optString("title"),
                                dueDateJalali = json.optString("dueDateJalali"),
                                dueTime = json.optString("dueTime").takeIf { it.isNotBlank() },
                                priority = try { TaskPriority.valueOf(json.optString("priority", "HIGH")) } catch (e: Exception) { TaskPriority.HIGH },
                                category = json.optString("category", "کاری"),
                                hasAlarm = json.optBoolean("hasAlarm", true)
                            )
                        } catch (e: Exception) {
                            null
                        }
                    }
                    AssistantChatMessage(
                        id = entity.messageId,
                        role = if (entity.role == "user") ChatRole.USER else ChatRole.ASSISTANT,
                        content = entity.content,
                        timestamp = entity.timestamp,
                        suggestedTask = suggestedTask,
                        isTaskSaved = entity.isTaskSaved
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    private val _isSecretaryThinking = MutableStateFlow(false)
    val isSecretaryThinking: StateFlow<Boolean> = _isSecretaryThinking.asStateFlow()

    fun initSecretaryGreetingIfNeeded() {
        viewModelScope.launch {
            val existing = aiChatDao.getAllMessagesSync()
            if (existing.isEmpty()) {
                val today = JalaliCalendar.now()
                val tasks = todayTasks.value
                val pending = tasks.count { !it.isCompleted }
                val completed = tasks.count { it.isCompleted }
                val overdue = allTasks.value.count { it.dueDateJalali < today.formatNumeric(false) && !it.isCompleted }

                val greetingText = buildString {
                    appendLine("سلام و درود! من دستیار و منشی هوشمند اختصاصی شما در **GMTask** هستم. 🤖✨")
                    appendLine("👤 مدیریت اجرایی: **Mehran.sabzali96@gmail.com**")
                    appendLine("📅 امروز: **${today.formatDetailed()}**")
                    appendLine()
                    if (tasks.isEmpty()) {
                        appendLine("📌 در حال حاضر برای امروز برنامه فعالی ثبت نشده است. مایلید جلسات، قرارهای کاری یا وظایف جدید را با هم زمان‌بندی کنیم؟")
                    } else {
                        appendLine("📊 **گزارش راهبردی و وضعیت روزانه شما:**")
                        appendLine("• وظایف در انتظار امروز: **$pending** مورد")
                        appendLine("• وظایف انجام‌شده: **$completed** مورد")
                        if (overdue > 0) {
                            appendLine("• وظایف معوقه نیازمند اقدام: **$overdue** مورد ⚠️")
                        }
                        appendLine()
                        appendLine("من برای تحلیل اولویت‌ها، تدوین جدول زمان‌بندی ساعت‌به‌ساعت، تقسیم کارهای سنگین و حفظ تمرکز حداکثری در خدمت شما هستم. از دکمه‌های سریع زیر یا پیام صوتی و متنی استفاده کنید!")
                    }
                }

                aiChatDao.insertMessage(
                    AiChatMessageEntity(
                        role = "assistant",
                        content = greetingText,
                        providerName = aiConfig.value.provider.displayNameFa,
                        modelName = aiConfig.value.getEffectiveModel()
                    )
                )
            }
        }
    }

    fun sendSecretaryMessage(text: String) {
        if (text.isBlank()) return
        val cleanText = text.trim()

        viewModelScope.launch {
            val userMsgEntity = AiChatMessageEntity(
                role = "user",
                content = cleanText,
                providerName = aiConfig.value.provider.displayNameFa,
                modelName = aiConfig.value.getEffectiveModel()
            )
            aiChatDao.insertMessage(userMsgEntity)
            _isSecretaryThinking.value = true

            try {
                val currentHistory = secretaryMessages.value
                val currentConfig = aiConfig.value
                val currentMemories = aiMemories.value

                val response = GeminiAiAssistant.chatWithSecretary(
                    userMessage = cleanText,
                    conversationHistory = currentHistory,
                    allTasks = allTasks.value,
                    todayTasks = todayTasks.value,
                    notes = allNotes.value,
                    config = currentConfig,
                    memories = currentMemories
                )

                val taskJson = response.suggestedTask?.let { t ->
                    JSONObject().apply {
                        put("title", t.title)
                        put("dueDateJalali", t.dueDateJalali)
                        put("dueTime", t.dueTime ?: "")
                        put("priority", t.priority.name)
                        put("category", t.category)
                        put("hasAlarm", t.hasAlarm)
                    }.toString()
                }

                aiChatDao.insertMessage(
                    AiChatMessageEntity(
                        messageId = response.id,
                        role = "assistant",
                        content = response.content,
                        providerName = currentConfig.provider.displayNameFa,
                        modelName = currentConfig.getEffectiveModel(),
                        suggestedTaskJson = taskJson,
                        isTaskSaved = response.isTaskSaved
                    )
                )
            } catch (e: Exception) {
                val fallback = GeminiAiAssistant.generateLocalSecretaryResponse(
                    input = cleanText,
                    allTasks = allTasks.value,
                    todayTasks = todayTasks.value,
                    notes = allNotes.value
                )
                aiChatDao.insertMessage(
                    AiChatMessageEntity(
                        role = "assistant",
                        content = fallback.content,
                        providerName = "محلی (Local)",
                        modelName = "هوشمند محلی"
                    )
                )
            } finally {
                _isSecretaryThinking.value = false
            }
        }
    }

    fun saveSuggestedTaskFromSecretary(messageId: String, task: TaskEntity) {
        viewModelScope.launch {
            saveTask(task)
            val allMsgs = aiChatDao.getAllMessagesSync()
            val target = allMsgs.firstOrNull { it.messageId == messageId }
            if (target != null) {
                aiChatDao.markTaskSaved(target.id)
            }
        }
    }

    fun clearSecretaryChat() {
        viewModelScope.launch {
            aiChatDao.clearAllMessages()
            initSecretaryGreetingIfNeeded()
        }
    }

    /**
     * Automatically organizes and assigns realistic time slots for today's tasks
     * according to chronotype energy peaks and task priorities.
     */
    fun autoOptimizeTodaySchedule(onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val tasks = todayTasks.value
            if (tasks.isEmpty()) {
                onComplete(0)
                return@launch
            }
            val optimized = GeminiAiAssistant.autoAssignOptimalTimes(tasks)
            repository.updateTasks(optimized)

            val count = optimized.size
            val msg = "من وظایف امروز شما ($count مورد) را بر مبنای ساعات اوج تمرکز، ریتم انرژی زیستی و اولویت‌ها زمان‌بندی کردم. اکنون جدول زمانی در تب برنامه‌ریزی به‌روزرسانی شده است."
            aiChatDao.insertMessage(
                AiChatMessageEntity(
                    role = "assistant",
                    content = msg,
                    providerName = aiConfig.value.provider.displayNameFa,
                    modelName = aiConfig.value.getEffectiveModel()
                )
            )
            onComplete(count)
        }
    }

    /**
     * Requests high-value creative advice and actionable coaching based on the user's current workload.
     */
    fun requestCreativeAdvice(categoryHint: String = "عمومی", onResult: (String) -> Unit) {
        viewModelScope.launch {
            _isSecretaryThinking.value = true
            try {
                val all = allTasks.value
                val today = todayTasks.value
                val overdue = all.filter { !it.isCompleted && it.dueDateJalali < JalaliCalendar.now().formatNumeric(false) }

                val prompt = buildString {
                    appendLine("به عنوان مشاور ارشد بهره‌وری و مربی فردی خلاق:")
                    appendLine("کاربر در سیستم مدیریت وظایف GMTask دارای مشخصات زیر است:")
                    appendLine("- تعداد وظایف امروز: ${today.size} (در انتظار: ${today.count { !it.isCompleted }}، انجام‌شده: ${today.count { it.isCompleted }})")
                    appendLine("- تعداد وظایف معوقه: ${overdue.size}")
                    appendLine("- حیطه درخواستی: $categoryHint")
                    if (today.any { !it.isCompleted }) {
                        appendLine("عناوین کارهای در انتظار امروز:")
                        today.filter { !it.isCompleted }.take(5).forEach {
                            appendLine("• ${it.title} (اولویت: ${it.priority.titleFa})")
                        }
                    }
                    appendLine("\nلطفاً یک راهنمای بسیار خلاقانه، الهام‌بخش، ساختاریافته و کاملاً کاربردی (شامل ۱. بینش روانشناختی/ایده نو، ۲. اقدام عملی ۲ دقیقه‌ای، ۳. توصیه برای تعادل ذهن) به زبان فارسی شیوا ارائه بده.")
                }

                val config = aiConfig.value
                val reply = try {
                    UniversalAiClient.generateChatResponse(
                        config = config,
                        systemPrompt = "شما یک مربی و مشاور فوق‌العاده خلاق، حکیم و راهنمای استراتژیک فردی هستید که با متدهای روز دنیا (مثل قانون ۲ دقیقه، تفکر اصول اولیه، تمرکز عمیق و ریتم بیولوژیکی) به مدیران راهکار می‌دهید.",
                        history = emptyList(),
                        userMessage = prompt
                    )
                } catch (e: Exception) {
                    GeminiAiAssistant.generateLocalCreativeAdvice(categoryHint, today, overdue)
                }
                onResult(reply)
            } finally {
                _isSecretaryThinking.value = false
            }
        }
    }

    // --- AI Multi-Provider Configuration Methods ---
    fun selectAiProvider(provider: AiProviderType) {
        viewModelScope.launch {
            aiSettingsRepository.saveProvider(provider)
        }
    }

    fun saveProviderSettings(
        provider: AiProviderType,
        apiKey: String,
        baseUrl: String,
        model: String,
        setAsActive: Boolean = true
    ) {
        viewModelScope.launch {
            aiSettingsRepository.saveProviderSettings(
                provider = provider,
                apiKey = apiKey.trim(),
                baseUrl = baseUrl.trim(),
                model = model.trim(),
                setAsActive = setAsActive
            )
        }
    }

    fun saveGeminiConfig(apiKey: String, model: String) {
        viewModelScope.launch {
            aiSettingsRepository.saveGeminiConfig(apiKey.trim(), model.trim())
        }
    }

    fun saveOpenAiConfig(apiKey: String, baseUrl: String, model: String) {
        viewModelScope.launch {
            aiSettingsRepository.saveOpenAiConfig(apiKey.trim(), baseUrl.trim(), model.trim())
        }
    }

    fun saveOpenRouterConfig(apiKey: String, model: String) {
        viewModelScope.launch {
            aiSettingsRepository.saveOpenRouterConfig(apiKey.trim(), model.trim())
        }
    }

    fun saveClaudeConfig(apiKey: String, baseUrl: String, model: String) {
        viewModelScope.launch {
            aiSettingsRepository.saveClaudeConfig(apiKey.trim(), baseUrl.trim(), model.trim())
        }
    }

    fun saveCustomAiConfig(apiKey: String, baseUrl: String, model: String) {
        viewModelScope.launch {
            aiSettingsRepository.saveCustomConfig(apiKey.trim(), baseUrl.trim(), model.trim())
        }
    }

    fun testAiConnection(config: AiRequestConfig, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = UniversalAiClient.testConnection(config)
            onResult(result)
        }
    }

    // --- AI User Memory / Knowledge Base Management Methods ---
    fun addOrUpdateMemory(memory: AiUserMemoryEntity) {
        viewModelScope.launch {
            aiMemoryDao.insertOrUpdateMemory(memory.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            aiMemoryDao.deleteMemoryById(id)
        }
    }

    fun resetMemoriesToDefault() {
        viewModelScope.launch {
            aiMemoryDao.clearAllMemories()
            val defaultMemories = listOf(
                AiUserMemoryEntity(
                    memoryKey = "PROFILE",
                    titleFa = "هویت و ایمیل کاربر",
                    content = "نام: مهران | ایمیل: Mehran.sabzali96@gmail.com | نقش: مدیر ارشد پروژه و توسعه‌دهنده نرم‌افزار",
                    category = "هویت"
                ),
                AiUserMemoryEntity(
                    memoryKey = "WORK_STYLE",
                    titleFa = "سبک کاری و ترجیحات زمانی",
                    content = "علاقه‌مند به تکنیک پومودورو، دسته‌بندی با ماتریس آیزنهاور، اولویت‌بندی کارهای بحرانی در ساعات اوج صبح و حفظ تمرکز عمیق",
                    category = "سبک کار"
                ),
                AiUserMemoryEntity(
                    memoryKey = "COMMUNICATION",
                    titleFa = "سبک پاسخگویی منشی هوشمند",
                    content = "پاسخ‌ها به زبان فارسی ساختاریافته، رسمی و مؤدبانه، همراه با تیترهای مشخص، بولت‌پوینت‌های دقیق و استخراج خودکار تسک‌ها برای تقویم",
                    category = "شخصی‌سازی"
                )
            )
            defaultMemories.forEach { aiMemoryDao.insertOrUpdateMemory(it) }
        }
    }

    fun addRecentVoiceCommand(commandText: String, categoryHint: String? = null) {
        val cleanText = commandText.trim()
        if (cleanText.isBlank()) return

        viewModelScope.launch {
            context.dataStore.edit { prefs ->
                val currentJson = prefs[KEY_RECENT_VOICE_COMMANDS]
                val currentList = if (!currentJson.isNullOrBlank()) {
                    RecentVoiceCommand.listFromJsonString(currentJson).toMutableList()
                } else {
                    RecentVoiceCommand.getDefaultInitialCommands().toMutableList()
                }

                val existingIndex = currentList.indexOfFirst { it.commandText.trim().equals(cleanText, ignoreCase = true) }
                if (existingIndex != -1) {
                    val existing = currentList[existingIndex]
                    currentList.removeAt(existingIndex)
                    currentList.add(0, existing.copy(
                        timestamp = System.currentTimeMillis(),
                        executionCount = existing.executionCount + 1,
                        categoryHint = categoryHint ?: existing.categoryHint
                    ))
                } else {
                    currentList.add(0, RecentVoiceCommand(
                        commandText = cleanText,
                        timestamp = System.currentTimeMillis(),
                        categoryHint = categoryHint ?: guessCategoryFromText(cleanText),
                        executionCount = 1
                    ))
                }

                val trimmedList = currentList.take(25)
                prefs[KEY_RECENT_VOICE_COMMANDS] = RecentVoiceCommand.listToJsonString(trimmedList)
            }
        }
    }

    fun removeRecentVoiceCommand(commandId: String) {
        viewModelScope.launch {
            context.dataStore.edit { prefs ->
                val currentJson = prefs[KEY_RECENT_VOICE_COMMANDS]
                val currentList = if (!currentJson.isNullOrBlank()) {
                    RecentVoiceCommand.listFromJsonString(currentJson).toMutableList()
                } else {
                    RecentVoiceCommand.getDefaultInitialCommands().toMutableList()
                }
                currentList.removeAll { it.id == commandId }
                prefs[KEY_RECENT_VOICE_COMMANDS] = RecentVoiceCommand.listToJsonString(currentList)
            }
        }
    }

    fun clearRecentVoiceCommands() {
        viewModelScope.launch {
            context.dataStore.edit { prefs ->
                prefs[KEY_RECENT_VOICE_COMMANDS] = "[]"
            }
        }
    }

    private fun guessCategoryFromText(text: String): String {
        return when {
            text.contains("جلسه") || text.contains("کاری") || text.contains("پروژه") || text.contains("مدیر") || text.contains("تیم") -> "کاری"
            text.contains("دارو") || text.contains("دکتر") || text.contains("بیمارستان") || text.contains("ورزش") || text.contains("سلامت") -> "سلامت"
            text.contains("مالی") || text.contains("بانک") || text.contains("قسط") || text.contains("چک") || text.contains("حساب") -> "مالی"
            text.contains("خرید") || text.contains("سوپرمارکت") || text.contains("فروشگاه") -> "خرید"
            text.contains("درس") || text.contains("امتحان") || text.contains("مطالعه") || text.contains("کتاب") -> "آموزش"
            text.contains("تماس") || text.contains("زنگ") || text.contains("پیام") -> "تماس"
            else -> "عمومی"
        }
    }
}
