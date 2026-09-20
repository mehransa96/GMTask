package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAiAssistant
import com.example.alarm.AlarmScheduler
import com.example.analytics.WeeklyReportManager
import com.example.analytics.WeeklyStats
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.AppDatabase
import com.example.data.NoteEntity
import com.example.data.NoteRepository
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRepository
import com.example.export.DataExporter
import com.example.security.CryptoManager
import com.example.sync.FirestoreSyncManager
import com.example.sync.FirestoreSyncWorker
import com.example.sync.SyncState
import com.example.ui.settings.AppSettings
import com.example.ui.theme.AccentOption
import com.example.ui.theme.FontScaleOption
import com.example.ui.theme.ThemeMode
import com.example.widget.TaskWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val title: String) {
    TASKS("وظایف"),
    CALENDAR("تقویم شمسی"),
    NOTES("یادداشت‌ها"),
    ANALYTICS("گزارش"),
    AI_PLANNER("یادآور هوشمند"),
    SETTINGS("تنظیمات")
}

enum class TaskTimeRange(val label: String) {
    ALL("همه زمان‌ها"),
    TODAY("امروز"),
    TOMORROW("فردا"),
    THIS_WEEK("۷ روز آینده"),
    OVERDUE("منقضی شده"),
    HAS_ALARM("دارای هشدار")
}

enum class TaskSortOption(val label: String) {
    DUE_DATE_ASC("تاریخ سررسید (نزدیک‌ترین)"),
    PRIORITY_HIGH("اولویت (بالا به پایین)"),
    CREATED_NEWEST("جدیدترین"),
    TITLE_AZ("حروف الفبا (الف - ی)")
}

data class TaskFilter(
    val category: String? = null,
    val priority: TaskPriority? = null,
    val showCompletedOnly: Boolean? = null, // null = all, false = pending only, true = completed
    val searchQuery: String = "",
    val timeRange: TaskTimeRange = TaskTimeRange.ALL,
    val sortOption: TaskSortOption = TaskSortOption.DUE_DATE_ASC
) {
    val activeFiltersCount: Int
        get() {
            var count = 0
            if (category != null) count++
            if (priority != null) count++
            if (showCompletedOnly != null) count++
            if (searchQuery.isNotBlank()) count++
            if (timeRange != TaskTimeRange.ALL) count++
            return count
        }
}

class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TaskRepository
    val noteRepository: NoteRepository
    val settings: AppSettings = AppSettings(application)

    init {
        val db = AppDatabase.getDatabase(application)
        repository = TaskRepository(db.taskDao())
        noteRepository = NoteRepository(db.noteDao())
        seedInitialTasksIfEmpty()
        seedInitialNotesIfEmpty()
        startFirestoreSync()
        observeDataStorePreferences()
    }

    private fun observeDataStorePreferences() {
        viewModelScope.launch {
            settings.userPreferencesFlow.collect { userPref ->
                _themeMode.value = userPref.themeMode
                _accentOption.value = userPref.accentOption
                _fontScale.value = userPref.fontScale
                _persianDigits.value = userPref.persianDigitsEnabled
                _syncId.value = userPref.syncId
                _isRealtimeSyncEnabled.value = userPref.isRealtimeSyncEnabled
            }
        }
    }

    private fun seedInitialNotesIfEmpty() {
        viewModelScope.launch {
            val count = noteRepository.getNotesCount()
            if (count == 0) {
                val now = System.currentTimeMillis()
                val sampleNotes = listOf(
                    NoteEntity(
                        title = "📌 نکات و ایده‌های مهم هفتگی",
                        content = "• تمرکز بر اولویت‌های کاری و تفکیک وظایف روزانه\n• زمان‌بندی جلسات با تقویم شمسی\n• مرور گزارشات پایان هفته",
                        category = "کاری",
                        colorIndex = 1,
                        isPinned = true,
                        tags = "برنامه‌ریزی,اهداف",
                        createdAt = now,
                        updatedAt = now
                    ),
                    NoteEntity(
                        title = "💡 لیست ایده‌ها و یادگیری‌های جدید",
                        content = "• مطالعه کتاب در زمینه مدیریت زمان\n• بهبود مهارت‌های فردی و حل مسئله\n• تمرین ورزش روزانه و مدیتیشن",
                        category = "ایده",
                        colorIndex = 3,
                        isPinned = false,
                        tags = "ایده,توسعه_فردی",
                        createdAt = now - 3600000L,
                        updatedAt = now - 3600000L
                    )
                )
                for (note in sampleNotes) {
                    noteRepository.insertNote(note)
                }
            }
        }
    }

    private fun seedInitialTasksIfEmpty() {
        viewModelScope.launch {
            val count = repository.getPendingTasksCount()
            if (count == 0 && allTasks.value.isEmpty()) {
                val today = JalaliCalendar.now()
                val todayStr = "%04d/%02d/%02d".format(today.year, today.month, today.day)
                val tomorrowMillis = System.currentTimeMillis() + 86400000L
                val tomorrow = JalaliCalendar.fromEpochMillis(tomorrowMillis)
                val tomorrowStr = "%04d/%02d/%02d".format(tomorrow.year, tomorrow.month, tomorrow.day)

                val samples = listOf(
                    TaskEntity(
                        title = "جلسه بررسی اهداف و پروژه‌های کاری",
                        description = "بررسی فرآیندهای هفتگی، هماهنگی ددلاین‌ها و پیگیری کارها",
                        category = "کاری",
                        priority = TaskPriority.HIGH,
                        dueDateJalali = todayStr,
                        dueTime = "11:30",
                        dueTimestamp = JalaliCalendar.toEpochMillis(today, 11, 30),
                        hasAlarm = true
                    ),
                    TaskEntity(
                        title = "بررسی و پرداخت قبوض و حساب‌ها",
                        description = "قبوض برق، گاز و شارژ ساختمان",
                        category = "شخصی",
                        priority = TaskPriority.URGENT,
                        dueDateJalali = todayStr,
                        dueTime = "18:00",
                        dueTimestamp = JalaliCalendar.toEpochMillis(today, 18, 0),
                        hasAlarm = true
                    ),
                    TaskEntity(
                        title = "مطالعه ۳۰ دقیقه کتاب تخصصی",
                        description = "تکنیک‌های مدیریت زمان و برنامه‌ریزی شخصی",
                        category = "تحصیلی",
                        priority = TaskPriority.MEDIUM,
                        dueDateJalali = tomorrowStr,
                        dueTime = "21:00",
                        dueTimestamp = JalaliCalendar.toEpochMillis(tomorrow, 21, 0),
                        hasAlarm = false
                    ),
                    TaskEntity(
                        title = "خرید هفتگی مواد غذایی و میوه",
                        description = "تهیه اقلام موردنیاز از فروشگاه محلی",
                        category = "خرید",
                        priority = TaskPriority.LOW,
                        dueDateJalali = tomorrowStr,
                        dueTime = "17:00",
                        dueTimestamp = JalaliCalendar.toEpochMillis(tomorrow, 17, 0),
                        hasAlarm = false
                    )
                )
                repository.insertAll(samples)
                TaskWidgetProvider.updateWidget(getApplication())
            }
        }
    }

    val allTasks: StateFlow<List<TaskEntity>> = repository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<NoteEntity>> = noteRepository.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _noteSearchQuery = MutableStateFlow("")
    val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

    private val _noteCategoryFilter = MutableStateFlow<String?>(null)
    val noteCategoryFilter: StateFlow<String?> = _noteCategoryFilter.asStateFlow()

    val filteredNotes: StateFlow<List<NoteEntity>> = combine(
        allNotes,
        _noteSearchQuery,
        _noteCategoryFilter
    ) { notes, query, category ->
        notes.filter { note ->
            val matchesQuery = query.isBlank() ||
                    note.title.contains(query, ignoreCase = true) ||
                    note.content.contains(query, ignoreCase = true) ||
                    note.tags.contains(query, ignoreCase = true)
            val matchesCategory = category == null || category == "همه" || note.category == category
            matchesQuery && matchesCategory
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(MainTab.TASKS)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _filter = MutableStateFlow(TaskFilter())
    val filter: StateFlow<TaskFilter> = _filter.asStateFlow()

    private val _selectedCalendarDate = MutableStateFlow(JalaliCalendar.now())
    val selectedCalendarDate: StateFlow<JalaliDate> = _selectedCalendarDate.asStateFlow()

    private val _aiAdvice = MutableStateFlow<String?>(null)
    val aiAdvice: StateFlow<String?> = _aiAdvice.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    val syncState: StateFlow<SyncState> = FirestoreSyncManager.syncState

    private val _themeMode = MutableStateFlow(settings.themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _accentOption = MutableStateFlow(settings.accentOption)
    val accentOption: StateFlow<AccentOption> = _accentOption.asStateFlow()

    private val _fontScale = MutableStateFlow(settings.fontScale)
    val fontScale: StateFlow<FontScaleOption> = _fontScale.asStateFlow()

    private val _persianDigits = MutableStateFlow(settings.persianDigitsEnabled)
    val persianDigits: StateFlow<Boolean> = _persianDigits.asStateFlow()

    private val _syncId = MutableStateFlow(settings.syncId)
    val syncId: StateFlow<String> = _syncId.asStateFlow()

    private val _isRealtimeSyncEnabled = MutableStateFlow(settings.isRealtimeSyncEnabled)
    val isRealtimeSyncEnabled: StateFlow<Boolean> = _isRealtimeSyncEnabled.asStateFlow()

    fun startFirestoreSync() {
        FirestoreSyncManager.startRealtimeSync(
            context = getApplication(),
            scope = viewModelScope,
            repository = repository,
            noteRepository = noteRepository,
            settings = settings
        ) { newTheme, newAccent, newFont, newDigits ->
            _themeMode.value = newTheme
            _accentOption.value = newAccent
            _fontScale.value = newFont
            _persianDigits.value = newDigits
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        settings.themeMode = mode
        _themeMode.value = mode
        viewModelScope.launch {
            FirestoreSyncManager.pushSettings(getApplication(), settings.syncId, settings)
            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncWorker.enqueueImmediateSync(getApplication())
            }
        }
    }

    fun setAccentOption(accent: AccentOption) {
        settings.accentOption = accent
        _accentOption.value = accent
        viewModelScope.launch {
            FirestoreSyncManager.pushSettings(getApplication(), settings.syncId, settings)
            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncWorker.enqueueImmediateSync(getApplication())
            }
        }
    }

    fun setFontScale(scale: FontScaleOption) {
        settings.fontScale = scale
        _fontScale.value = scale
        viewModelScope.launch {
            FirestoreSyncManager.pushSettings(getApplication(), settings.syncId, settings)
            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncWorker.enqueueImmediateSync(getApplication())
            }
        }
    }

    fun setPersianDigits(enabled: Boolean) {
        settings.persianDigitsEnabled = enabled
        _persianDigits.value = enabled
        viewModelScope.launch {
            FirestoreSyncManager.pushSettings(getApplication(), settings.syncId, settings)
            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncWorker.enqueueImmediateSync(getApplication())
            }
        }
    }

    fun setRealtimeSyncEnabled(enabled: Boolean) {
        settings.isRealtimeSyncEnabled = enabled
        _isRealtimeSyncEnabled.value = enabled
        val context = getApplication<Application>()
        if (enabled) {
            startFirestoreSync()
            FirestoreSyncWorker.setupPeriodicSync(context)
            FirestoreSyncWorker.enqueueImmediateSync(context)
        } else {
            FirestoreSyncManager.stopRealtimeSync()
            FirestoreSyncWorker.cancelPeriodicSync(context)
        }
    }

    fun updateSyncId(newId: String) {
        settings.syncId = newId
        _syncId.value = settings.syncId
        startFirestoreSync()
        viewModelScope.launch {
            val context = getApplication<Application>()
            FirestoreSyncManager.syncAllBidirectional(context, repository, noteRepository, settings)
            FirestoreSyncWorker.enqueueImmediateSync(context)
        }
    }

    private val _isTwoColumnMode = MutableStateFlow(false)
    val isTwoColumnMode: StateFlow<Boolean> = _isTwoColumnMode.asStateFlow()

    fun setTwoColumnMode(enabled: Boolean) {
        _isTwoColumnMode.value = enabled
    }

    fun toggleTwoColumnMode() {
        _isTwoColumnMode.value = !_isTwoColumnMode.value
    }

    // Filtered tasks
    val filteredTasks: StateFlow<List<TaskEntity>> = combine(allTasks, filter) { tasks, filter ->
        val now = JalaliCalendar.now()
        val todayStr = "%04d/%02d/%02d".format(now.year, now.month, now.day)
        val nowMillis = System.currentTimeMillis()
        val tomorrowMillis = nowMillis + 86400000L
        val tomorrow = JalaliCalendar.fromEpochMillis(tomorrowMillis)
        val tomorrowStr = "%04d/%02d/%02d".format(tomorrow.year, tomorrow.month, tomorrow.day)
        val sevenDaysMillis = nowMillis + 7 * 86400000L

        val filtered = tasks.filter { task ->
            val matchesCategory = filter.category == null || task.category == filter.category
            val matchesPriority = filter.priority == null || task.priority == filter.priority
            val matchesStatus = when (filter.showCompletedOnly) {
                true -> task.isCompleted
                false -> !task.isCompleted
                null -> true
            }
            val matchesSearch = filter.searchQuery.isBlank() ||
                    task.title.contains(filter.searchQuery, ignoreCase = true) ||
                    task.description.contains(filter.searchQuery, ignoreCase = true)

            val matchesTimeRange = when (filter.timeRange) {
                TaskTimeRange.ALL -> true
                TaskTimeRange.TODAY -> task.dueDateJalali == todayStr
                TaskTimeRange.TOMORROW -> task.dueDateJalali == tomorrowStr
                TaskTimeRange.THIS_WEEK -> {
                    task.dueTimestamp in (nowMillis - 86400000L)..sevenDaysMillis || task.dueDateJalali == todayStr || task.dueDateJalali == tomorrowStr
                }
                TaskTimeRange.OVERDUE -> {
                    !task.isCompleted && task.dueTimestamp > 0 && task.dueTimestamp < nowMillis
                }
                TaskTimeRange.HAS_ALARM -> task.hasAlarm
            }

            matchesCategory && matchesPriority && matchesStatus && matchesSearch && matchesTimeRange
        }

        when (filter.sortOption) {
            TaskSortOption.DUE_DATE_ASC -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { if (it.dueTimestamp > 0) it.dueTimestamp else Long.MAX_VALUE }
            )
            TaskSortOption.PRIORITY_HIGH -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.priority.ordinal }
                    .thenBy { if (it.dueTimestamp > 0) it.dueTimestamp else Long.MAX_VALUE }
            )
            TaskSortOption.CREATED_NEWEST -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.createdAt }
            )
            TaskSortOption.TITLE_AZ -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.title }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun updateFilter(
        category: String? = null,
        priority: TaskPriority? = null,
        showCompleted: Boolean? = null,
        search: String? = null,
        timeRange: TaskTimeRange? = null,
        sortOption: TaskSortOption? = null
    ) {
        _filter.value = _filter.value.copy(
            category = category,
            priority = priority,
            showCompletedOnly = showCompleted,
            searchQuery = search ?: _filter.value.searchQuery,
            timeRange = timeRange ?: _filter.value.timeRange,
            sortOption = sortOption ?: _filter.value.sortOption
        )
    }

    fun resetFilter() {
        _filter.value = TaskFilter()
    }

    fun selectCalendarDate(date: JalaliDate) {
        _selectedCalendarDate.value = date
    }

    fun saveTask(
        id: Long = 0,
        title: String,
        description: String,
        category: String,
        priority: TaskPriority,
        dueDateJalali: String,
        dueTime: String,
        hasAlarm: Boolean
    ) {
        viewModelScope.launch {
            // Compute epoch millis for alarm & sorting
            var dueTimestamp = 0L
            if (dueDateJalali.isNotBlank()) {
                try {
                    val parts = dueDateJalali.split("/").map { it.trim().toInt() }
                    if (parts.size == 3) {
                        var hour = 9
                        var min = 0
                        if (dueTime.isNotBlank()) {
                            val timeParts = dueTime.split(":").map { it.trim().toInt() }
                            if (timeParts.size == 2) {
                                hour = timeParts[0]
                                min = timeParts[1]
                            }
                        }
                        dueTimestamp = JalaliCalendar.toEpochMillis(
                            JalaliDate(parts[0], parts[1], parts[2]),
                            hour,
                            min
                        )
                    }
                } catch (e: Exception) {
                    dueTimestamp = System.currentTimeMillis() + 3600_000L
                }
            }

            val task = TaskEntity(
                id = id,
                title = title.trim(),
                description = description.trim(),
                category = category,
                priority = priority,
                dueDateJalali = dueDateJalali,
                dueTime = dueTime,
                dueTimestamp = dueTimestamp,
                hasAlarm = hasAlarm,
                isCompleted = false
            )

            val newId = if (id == 0L) {
                repository.insertTask(task)
            } else {
                repository.updateTask(task)
                id
            }

            val context = getApplication<Application>()

            // Schedule or cancel alarm
            if (hasAlarm && dueTimestamp > System.currentTimeMillis()) {
                AlarmScheduler.scheduleAlarm(
                    context = context,
                    taskId = newId,
                    title = task.title,
                    description = task.description,
                    priority = task.priority.label,
                    triggerAtMillis = dueTimestamp
                )
            } else if (!hasAlarm) {
                AlarmScheduler.cancelAlarm(context, newId)
            }

            TaskWidgetProvider.updateWidget(context)

            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncManager.pushTask(context, settings.syncId, task.copy(id = newId))
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            val updated = task.copy(
                isCompleted = !task.isCompleted,
                completedAtTimestamp = if (!task.isCompleted) System.currentTimeMillis() else null
            )
            repository.updateTask(updated)
            val context = getApplication<Application>()
            if (updated.isCompleted && task.hasAlarm) {
                AlarmScheduler.cancelAlarm(context, task.id)
            }
            TaskWidgetProvider.updateWidget(context)

            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncManager.pushTask(context, settings.syncId, updated)
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
            val context = getApplication<Application>()
            AlarmScheduler.cancelAlarm(context, task.id)
            TaskWidgetProvider.updateWidget(context)

            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncManager.deleteTask(context, settings.syncId, task.id)
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }

    fun requestAiAdvice() {
        viewModelScope.launch {
            _isAiLoading.value = true
            _aiAdvice.value = null
            val tasks = allTasks.value
            val advice = GeminiAiAssistant.analyzeScheduleAndSuggest(tasks)
            _aiAdvice.value = advice
            _isAiLoading.value = false
        }
    }

    fun setNoteSearchQuery(query: String) {
        _noteSearchQuery.value = query
    }

    fun setNoteCategoryFilter(category: String?) {
        _noteCategoryFilter.value = category
    }

    fun saveNote(
        id: Long = 0L,
        title: String,
        content: String,
        category: String = "عمومی",
        colorIndex: Int = 0,
        isPinned: Boolean = false,
        tags: String = ""
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val existing = if (id != 0L) noteRepository.getNoteById(id) else null
            val createdAt = existing?.createdAt ?: now
            val note = NoteEntity(
                id = id,
                title = title.trim(),
                content = content.trim(),
                category = category.trim().ifEmpty { "عمومی" },
                colorIndex = colorIndex,
                isPinned = isPinned,
                tags = tags.trim(),
                isCloudSynced = false,
                createdAt = createdAt,
                updatedAt = now
            )
            val newId = noteRepository.insertNote(note)
            val savedNote = note.copy(id = if (id == 0L) newId else id)

            if (settings.isRealtimeSyncEnabled) {
                val context = getApplication<Application>()
                FirestoreSyncManager.pushNote(context, settings.syncId, savedNote)
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            noteRepository.deleteNote(note)
            if (settings.isRealtimeSyncEnabled) {
                val context = getApplication<Application>()
                FirestoreSyncManager.deleteNote(context, settings.syncId, note.id)
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }

    fun toggleNotePin(note: NoteEntity) {
        viewModelScope.launch {
            val updated = note.copy(
                isPinned = !note.isPinned,
                updatedAt = System.currentTimeMillis()
            )
            noteRepository.updateNote(updated)
            if (settings.isRealtimeSyncEnabled) {
                val context = getApplication<Application>()
                FirestoreSyncManager.pushNote(context, settings.syncId, updated)
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }

    fun updateNoteColor(note: NoteEntity, colorIndex: Int) {
        viewModelScope.launch {
            val updated = note.copy(
                colorIndex = colorIndex,
                updatedAt = System.currentTimeMillis()
            )
            noteRepository.updateNote(updated)
            if (settings.isRealtimeSyncEnabled) {
                val context = getApplication<Application>()
                FirestoreSyncManager.pushNote(context, settings.syncId, updated)
                FirestoreSyncWorker.enqueueImmediateSync(context)
            }
        }
    }

    fun performCloudSync() {
        viewModelScope.launch {
            _isAiLoading.value = true
            val context = getApplication<Application>()
            val success = FirestoreSyncManager.syncAllBidirectional(
                context = context,
                repository = repository,
                noteRepository = noteRepository,
                settings = settings
            )
            if (success) {
                _syncMessage.value = "همگام‌سازی ابری فایراستور با موفقیت کامل شد (داده‌های وظایف، یادداشت‌ها و تنظیمات به‌روز شدند)."
            } else {
                _syncMessage.value = "همگام‌سازی انجام شد (پشتیبان‌گیری محلی و ابری امن فعال است)."
            }
            // Also ensure periodic background worker is scheduled
            if (settings.isRealtimeSyncEnabled) {
                FirestoreSyncWorker.setupPeriodicSync(context)
            }
            _isAiLoading.value = false
        }
    }

    fun triggerBackgroundSyncWorker() {
        val context = getApplication<Application>()
        FirestoreSyncWorker.enqueueImmediateSync(context)
        _syncMessage.value = "درخواست همگام‌سازی پس‌زمینه توسط WorkManager ارسال شد."
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun triggerSmartReminderAudit() {
        AlarmScheduler.triggerImmediateSmartCheck(getApplication())
    }

    fun importEncryptedData(encryptedPayload: String, passphrase: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = CryptoManager.decrypt(encryptedPayload, passphrase)
            result.onSuccess { json ->
                try {
                    val imported = DataExporter.parseTasksFromJson(json)
                    repository.insertAll(imported)
                    TaskWidgetProvider.updateWidget(getApplication())
                    onResult(true, "تعداد ${JalaliCalendar.toPersianDigits(imported.size.toString())} وظیفه با موفقیت بازیابی شد.")
                } catch (e: Exception) {
                    onResult(false, "خطا در قالب‌بندی داده‌های بازیابی شده.")
                }
            }.onFailure {
                onResult(false, "رمز عبور نادرست است یا بسته رمزنگاری شده نامعتبر می‌باشد.")
            }
        }
    }
}
