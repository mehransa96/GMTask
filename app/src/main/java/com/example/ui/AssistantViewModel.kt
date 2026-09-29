package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.ai.AiRequestConfig
import com.example.ai.AssistantChatMessage
import com.example.ai.DayPlanner
import com.example.ai.LocalSecretary
import com.example.ai.ChatRole
import com.example.ai.GeminiAiAssistant
import com.example.ai.UniversalAiClient
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.AiChatMessageEntity
import com.example.data.AiProviderType
import com.example.data.AiUserMemoryEntity
import com.example.data.AllAiSettings
import com.example.data.NoteEntity
import com.example.data.RecentVoiceCommand
import com.example.data.RecentVoiceCommands
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The AI assistant: secretary chat (persisted in Room), long-term memory, provider settings,
 * creative advice, schedule optimisation and recent voice commands.
 *
 * Task mutations still go through [com.example.data.TaskRepository], so everything the
 * assistant creates is synced and scheduled like any other task.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer.from(application)
    private val repository = container.taskRepository
    private val aiSettingsRepository = container.aiSettingsRepository
    private val preferences = container.preferences
    private val aiChatDao = container.database.aiChatDao()
    private val aiMemoryDao = container.database.aiMemoryDao()
    private val today: StateFlow<JalaliDate> = container.todayClock.today

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    val aiConfig: StateFlow<AiRequestConfig> = aiSettingsRepository.aiConfigFlow.state(AiRequestConfig())
    val allAiSettings: StateFlow<AllAiSettings> = aiSettingsRepository.allAiSettingsFlow.state(AllAiSettings())
    val aiMemories: StateFlow<List<AiUserMemoryEntity>> = aiMemoryDao.getAllMemories().state(emptyList())
    val recentVoiceCommands: StateFlow<List<RecentVoiceCommand>> =
        preferences.recentVoiceCommands.state(RecentVoiceCommand.getDefaultInitialCommands())

    // Context the assistant reasons over.
    private val allTasks: StateFlow<List<TaskEntity>> = repository.getAllTasks().state(emptyList())
    private val todayTasks: StateFlow<List<TaskEntity>> =
        today.flatMapLatest { repository.getTasksByDate(it.formatNumeric(false)) }.state(emptyList())
    private val allNotes: StateFlow<List<NoteEntity>> = repository.getAllNotes().state(emptyList())

    val secretaryMessages: StateFlow<List<AssistantChatMessage>> = aiChatDao.getAllMessages()
        .map { entities -> entities.map(::toChatMessage) }
        .state(emptyList())

    private val _isSecretaryThinking = MutableStateFlow(false)
    val isSecretaryThinking: StateFlow<Boolean> = _isSecretaryThinking.asStateFlow()

    init {
        viewModelScope.launch {
            if (aiMemoryDao.getAllMemoriesSync().isEmpty()) {
                defaultAiMemories().forEach { aiMemoryDao.insertOrUpdateMemory(it) }
            }
        }
        initSecretaryGreetingIfNeeded()
    }

    // ---------------------------------------------------------------------------------------------
    // Secretary chat
    // ---------------------------------------------------------------------------------------------

    fun initSecretaryGreetingIfNeeded() {
        viewModelScope.launch {
            if (aiChatDao.getAllMessagesSync().isNotEmpty()) return@launch
            aiChatDao.insertMessage(assistantMessage(buildGreeting()))
        }
    }

    /**
     * Reads tasks straight from the repository: at start-up the StateFlows above have no
     * collectors yet, so their values would still be empty and the greeting would wrongly say
     * there is nothing planned today.
     */
    private suspend fun buildGreeting(): String {
        val todayDate = today.value
        val todayStr = todayDate.formatNumeric(false)
        val all = repository.getAllTasksSync()
        val tasks = all.filter { it.dueDateJalali == todayStr }
        val pending = tasks.count { !it.isCompleted }
        val completed = tasks.count { it.isCompleted }
        val overdue = all.count { !it.isCompleted && isBefore(it.dueDateJalali, todayDate) }
        return buildString {
            appendLine("سلام و درود! من دستیار و منشی هوشمند اختصاصی شما در **GMTask** هستم. 🤖✨")
            appendLine("📅 امروز: **${todayDate.formatDetailed()}**")
            appendLine()
            if (tasks.isEmpty()) {
                appendLine("📌 در حال حاضر برای امروز برنامه فعالی ثبت نشده است. مایلید جلسات، قرارهای کاری یا وظایف جدید را با هم زمان‌بندی کنیم؟")
            } else {
                appendLine("📊 **گزارش راهبردی و وضعیت روزانه شما:**")
                appendLine("• وظایف در انتظار امروز: **$pending** مورد")
                appendLine("• وظایف انجام‌شده: **$completed** مورد")
                if (overdue > 0) appendLine("• وظایف معوقه نیازمند اقدام: **$overdue** مورد ⚠️")
                appendLine()
                appendLine("من برای تحلیل اولویت‌ها، تدوین جدول زمان‌بندی ساعت‌به‌ساعت، تقسیم کارهای سنگین و حفظ تمرکز حداکثری در خدمت شما هستم. از دکمه‌های سریع زیر یا پیام صوتی و متنی استفاده کنید!")
            }
        }
    }

    fun sendSecretaryMessage(text: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        viewModelScope.launch {
            val config = aiConfig.value
            aiChatDao.insertMessage(
                AiChatMessageEntity(
                    role = ROLE_USER,
                    content = cleanText,
                    providerName = config.provider.displayNameFa,
                    modelName = config.getEffectiveModel()
                )
            )
            _isSecretaryThinking.value = true
            try {
                val response = GeminiAiAssistant.chatWithSecretary(
                    userMessage = cleanText,
                    conversationHistory = secretaryMessages.value,
                    allTasks = allTasks.value,
                    todayTasks = todayTasks.value,
                    notes = allNotes.value,
                    config = config,
                    memories = aiMemories.value
                )
                aiChatDao.insertMessage(
                    AiChatMessageEntity(
                        messageId = response.id,
                        role = ROLE_ASSISTANT,
                        content = response.content,
                        providerName = config.provider.displayNameFa,
                        modelName = config.getEffectiveModel(),
                        suggestedTaskJson = response.suggestedTask?.let(::encodeSuggestedTask),
                        isTaskSaved = response.isTaskSaved
                    )
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val fallback = LocalSecretary.respond(
                    input = cleanText,
                    allTasks = allTasks.value,
                    todayTasks = todayTasks.value,
                    notes = allNotes.value
                )
                aiChatDao.insertMessage(
                    AiChatMessageEntity(
                        role = ROLE_ASSISTANT,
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
            repository.saveTask(task)
            aiChatDao.getAllMessagesSync().firstOrNull { it.messageId == messageId }?.let {
                aiChatDao.markTaskSaved(it.id)
            }
        }
    }

    fun clearSecretaryChat() {
        viewModelScope.launch {
            aiChatDao.clearAllMessages()
            aiChatDao.insertMessage(assistantMessage(buildGreeting()))
        }
    }

    /** Assigns time slots to today's tasks by priority and energy curve, then reports in chat. */
    fun autoOptimizeTodaySchedule(onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val tasks = todayTasks.value
            if (tasks.isEmpty()) {
                onComplete(0)
                return@launch
            }
            // Only tasks that actually received a time are saved (and synced/rescheduled).
            val changed = DayPlanner.assignOptimalTimes(tasks).zip(tasks).filter { (new, old) -> new != old }.map { it.first }
            repository.updateTasks(changed)
            val count = changed.size
            val message = if (count == 0) {
                "همه وظایف باز امروز از قبل ساعت دارند یا زمان آزادی باقی نمانده بود؛ چیزی تغییر نکرد."
            } else {
                PersianText.toPersianDigits(
                    "برای $count وظیفهٔ بدون ساعت امروز، بر اساس اولویت و بازه‌های آزاد، ساعت پیشنهاد و ثبت کردم. جدول زمانی در تب برنامه‌ریزی به‌روز شد."
                )
            }
            aiChatDao.insertMessage(assistantMessage(message))
            onComplete(count)
        }
    }

    fun requestCreativeAdvice(categoryHint: String = "عمومی", onResult: (String) -> Unit) {
        viewModelScope.launch {
            _isSecretaryThinking.value = true
            try {
                val todayList = todayTasks.value
                val todayDate = today.value
                val overdue = allTasks.value.filter { !it.isCompleted && isBefore(it.dueDateJalali, todayDate) }
                val pendingToday = todayList.filter { !it.isCompleted }
                val prompt = buildString {
                    appendLine("به عنوان مشاور ارشد بهره‌وری و مربی فردی خلاق:")
                    appendLine("کاربر در سیستم مدیریت وظایف GMTask دارای مشخصات زیر است:")
                    appendLine("- تعداد وظایف امروز: ${todayList.size} (در انتظار: ${pendingToday.size}، انجام‌شده: ${todayList.size - pendingToday.size})")
                    appendLine("- تعداد وظایف معوقه: ${overdue.size}")
                    appendLine("- حیطه درخواستی: $categoryHint")
                    if (pendingToday.isNotEmpty()) {
                        appendLine("عناوین کارهای در انتظار امروز:")
                        pendingToday.take(5).forEach { appendLine("• ${it.title} (اولویت: ${it.priority.titleFa})") }
                    }
                    appendLine("\nلطفاً یک راهنمای بسیار خلاقانه، الهام‌بخش، ساختاریافته و کاملاً کاربردی (شامل ۱. بینش روانشناختی/ایده نو، ۲. اقدام عملی ۲ دقیقه‌ای، ۳. توصیه برای تعادل ذهن) به زبان فارسی شیوا ارائه بده.")
                }
                val reply = try {
                    UniversalAiClient.generateChatResponse(
                        config = aiConfig.value,
                        systemPrompt = CREATIVE_COACH_SYSTEM_PROMPT,
                        history = emptyList(),
                        userMessage = prompt
                    )
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    LocalSecretary.creativeAdvice(categoryHint, todayList, overdue)
                }
                onResult(reply)
            } finally {
                _isSecretaryThinking.value = false
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Provider settings
    // ---------------------------------------------------------------------------------------------

    fun saveProviderSettings(
        provider: AiProviderType,
        apiKey: String,
        baseUrl: String,
        model: String,
        setAsActive: Boolean = true
    ) {
        viewModelScope.launch {
            aiSettingsRepository.saveProviderSettings(provider, apiKey.trim(), baseUrl.trim(), model.trim(), setAsActive)
        }
    }

    fun saveGeminiConfig(apiKey: String, model: String) {
        viewModelScope.launch { aiSettingsRepository.saveGeminiConfig(apiKey.trim(), model.trim()) }
    }

    /** One voice-chat turn with the configured provider; the conversation is not stored. */
    fun voiceChatReply(text: String, history: List<Pair<String, String>>, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = try {
                val reply = UniversalAiClient.generateChatResponse(
                    config = aiConfig.value,
                    systemPrompt = VOICE_CHAT_SYSTEM_PROMPT,
                    history = history,
                    userMessage = text
                ).trim()
                if (reply.isEmpty()) Result.failure(IllegalStateException("empty reply")) else Result.success(reply)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
            onResult(result)
        }
    }

    fun testAiConnection(config: AiRequestConfig, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch { onResult(UniversalAiClient.testConnection(config)) }
    }

    // ---------------------------------------------------------------------------------------------
    // Memory
    // ---------------------------------------------------------------------------------------------

    fun addOrUpdateMemory(memory: AiUserMemoryEntity) {
        viewModelScope.launch { aiMemoryDao.insertOrUpdateMemory(memory.copy(updatedAt = System.currentTimeMillis())) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { aiMemoryDao.deleteMemoryById(id) }
    }

    fun resetMemoriesToDefault() {
        viewModelScope.launch {
            aiMemoryDao.clearAllMemories()
            defaultAiMemories().forEach { aiMemoryDao.insertOrUpdateMemory(it) }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Recent voice commands
    // ---------------------------------------------------------------------------------------------

    fun addRecentVoiceCommand(commandText: String, categoryHint: String? = null) {
        viewModelScope.launch { preferences.recordVoiceCommand(commandText, categoryHint) }
    }

    fun removeRecentVoiceCommand(commandId: String) {
        viewModelScope.launch { preferences.removeVoiceCommand(commandId) }
    }

    fun clearRecentVoiceCommands() {
        viewModelScope.launch { preferences.clearVoiceCommands() }
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private fun assistantMessage(content: String): AiChatMessageEntity {
        val config = aiConfig.value
        return AiChatMessageEntity(
            role = ROLE_ASSISTANT,
            content = content,
            providerName = config.provider.displayNameFa,
            modelName = config.getEffectiveModel()
        )
    }

    private fun isBefore(dateJalali: String, reference: JalaliDate): Boolean =
        JalaliDate.parse(dateJalali)?.let { it < reference } ?: false

    private fun toChatMessage(entity: AiChatMessageEntity) = AssistantChatMessage(
        id = entity.messageId,
        role = if (entity.role == ROLE_USER) ChatRole.USER else ChatRole.ASSISTANT,
        content = entity.content,
        timestamp = entity.timestamp,
        suggestedTask = entity.suggestedTaskJson?.let(::decodeSuggestedTask),
        isTaskSaved = entity.isTaskSaved
    )

    private fun encodeSuggestedTask(t: TaskEntity): String = JSONObject()
        .put("title", t.title)
        .put("dueDateJalali", t.dueDateJalali)
        .put("dueTime", t.dueTime ?: "")
        .put("priority", t.priority.name)
        .put("category", t.category)
        .put("hasAlarm", t.hasAlarm)
        .toString()

    private fun decodeSuggestedTask(json: String): TaskEntity? = try {
        val o = JSONObject(json)
        TaskEntity(
            title = o.optString("title"),
            dueDateJalali = o.optString("dueDateJalali"),
            dueTime = o.optString("dueTime").takeIf { it.isNotBlank() },
            priority = TaskPriority.entries.firstOrNull { it.name == o.optString("priority") } ?: TaskPriority.HIGH,
            category = o.optString("category", "کاری"),
            hasAlarm = o.optBoolean("hasAlarm", true)
        )
    } catch (e: Exception) {
        null
    }

    /**
     * Neutral starter knowledge for the assistant. It must not contain personal data: earlier
     * versions shipped the developer's name and e-mail as every user's "profile".
     */
    private fun defaultAiMemories(): List<AiUserMemoryEntity> = listOf(
        AiUserMemoryEntity(
            memoryKey = "PROFILE",
            titleFa = "درباره من",
            content = "اطلاعاتی که دوست دارید دستیار درباره شما بداند (مثلاً نقش، حوزه کاری و اهداف) را اینجا بنویسید.",
            category = "هویت"
        ),
        AiUserMemoryEntity(
            memoryKey = "WORK_STYLE",
            titleFa = "سبک کاری و ترجیحات زمانی",
            content = "اولویت‌بندی کارهای مهم در ساعات پرانرژی روز و حفظ تمرکز عمیق",
            category = "سبک کار"
        ),
        AiUserMemoryEntity(
            memoryKey = "COMMUNICATION",
            titleFa = "سبک پاسخگویی دستیار",
            content = "پاسخ‌ها به زبان فارسی، ساختاریافته و مؤدبانه، همراه با تیترهای مشخص و پیشنهاد کارهای قابل ثبت در تقویم",
            category = "شخصی‌سازی"
        )
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
        const val CREATIVE_COACH_SYSTEM_PROMPT =
            "شما یک مربی و مشاور فوق‌العاده خلاق، حکیم و راهنمای استراتژیک فردی هستید که با متدهای روز دنیا (مثل قانون ۲ دقیقه، تفکر اصول اولیه، تمرکز عمیق و ریتم بیولوژیکی) به مدیران راهکار می‌دهید."
        /** Replies are read aloud, so they must be short and free of markdown. */
        const val VOICE_CHAT_SYSTEM_PROMPT =
            "شما دستیار گفتاری برنامهٔ GMTask هستید. به فارسی روان، کوتاه (حداکثر چند جمله) و بدون قالب‌بندی مارک‌داون پاسخ دهید، چون پاسخ بلند خوانده می‌شود."
    }
}
