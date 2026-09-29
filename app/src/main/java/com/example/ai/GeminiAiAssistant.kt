package com.example.ai

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

object GeminiAiAssistant {

    /**
     * Supplies the user's current AI settings to call sites that do not pass a config
     * explicitly (voice dialog, planner). Wired by the application container; the default
     * (no key) keeps everything on the local parser.
     */
    @Volatile
    var defaultConfigProvider: suspend () -> AiRequestConfig = { AiRequestConfig() }


    /**
     * Builds a detailed snapshot of the user's agenda, tasks, deadlines, and notes
     * so the assistant has complete contextual awareness.
     */
    fun buildAgendaContext(
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        notes: List<NoteEntity>
    ): String {
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(false)
        val todayDetails = today.formatDetailed()

        val completedToday = todayTasks.count { it.isCompleted }
        val pendingToday = todayTasks.count { !it.isCompleted }
        val highPriorityPendingToday = todayTasks.filter { !it.isCompleted && (it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT) }

        // Overdue tasks: dates strictly before today that are not completed
        val overdueTasks = allTasks.filter { it.dueDateJalali < todayStr && !it.isCompleted }

        // Tomorrow's date
        val tomorrow = today.plusDays(1)
        val tomorrowStr = tomorrow.formatNumeric(false)
        val tomorrowTasks = allTasks.filter { it.dueDateJalali == tomorrowStr }

        // Upcoming in next 7 days (excluding today and tomorrow)
        val nextWeekDates = (2..7).map { today.plusDays(it).formatNumeric(false) }.toSet()
        val upcomingTasks = allTasks.filter { it.dueDateJalali in nextWeekDates }

        val sb = StringBuilder()
        sb.appendLine("--- اطلاعات زمانی و وضعیت فعلی کاربر ---")
        sb.appendLine("امروز: $todayDetails ($todayStr)")
        sb.appendLine("فردا: ${tomorrow.formatDetailed()} ($tomorrowStr)")
        sb.appendLine("آمار امروز: $completedToday وظیفه تکمیل‌شده، $pendingToday وظیفه در انتظار (از این تعداد ${highPriorityPendingToday.size} وظیفه فوری/مهم)")
        sb.appendLine("وظایف معوقه (عقب‌افتاده از قبل): ${overdueTasks.size} مورد")

        sb.appendLine("\n--- لیست وظایف و قرارهای امروز ($todayStr) ---")
        if (todayTasks.isEmpty()) {
            sb.appendLine("(هیچ وظیفه‌ای برای امروز ثبت نشده است)")
        } else {
            todayTasks.sortedWith(compareBy<TaskEntity> { it.isCompleted }.thenBy { it.dueTime ?: "23:59" }).forEachIndexed { index, task ->
                val status = if (task.isCompleted) "[تکمیل‌شده ✅]" else "[در انتظار ⏳]"
                val time = task.dueTime?.let { "ساعت $it" } ?: "بدون ساعت مشخص"
                val priorityFa = when (task.priority) {
                    TaskPriority.URGENT -> "فوری"
                    TaskPriority.HIGH -> "مهم"
                    TaskPriority.MEDIUM -> "متوسط"
                    TaskPriority.LOW -> "عادی"
                }
                sb.appendLine("${index + 1}. $status ${task.title} | دسته: ${task.category} | اولویت: $priorityFa | زمان: $time")
            }
        }

        if (overdueTasks.isNotEmpty()) {
            sb.appendLine("\n--- لیست وظایف معوقه و عقب‌افتاده ---")
            overdueTasks.take(5).forEachIndexed { index, task ->
                sb.appendLine("${index + 1}. ${task.title} (تاریخ موعد: ${task.dueDateJalali}) - اولویت: ${task.priority.name}")
            }
        }

        if (tomorrowTasks.isNotEmpty()) {
            sb.appendLine("\n--- لیست برنامه‌ها و قرارهای فردا ($tomorrowStr) ---")
            tomorrowTasks.forEachIndexed { index, task ->
                val time = task.dueTime?.let { "ساعت $it" } ?: "بدون ساعت"
                sb.appendLine("${index + 1}. ${task.title} | زمان: $time | دسته: ${task.category}")
            }
        }

        if (upcomingTasks.isNotEmpty()) {
            sb.appendLine("\n--- سایر برنامه‌های این هفته ---")
            upcomingTasks.take(6).forEachIndexed { index, task ->
                sb.appendLine("• ${task.title} (${task.dueDateJalali} - ساعت ${task.dueTime ?: "-"})")
            }
        }

        val todayNote = notes.firstOrNull { it.dateJalali == todayStr }
        if (todayNote != null && todayNote.content.isNotBlank()) {
            sb.appendLine("\n--- یادداشت ثبت‌شده امروز کاربر ---")
            sb.appendLine(todayNote.content.take(300))
        }

        return sb.toString()
    }

    /**
     * Chat with the Executive AI Secretary.
     * Combines complete context awareness, persistent user memory, encouraging persona, and structured action detection.
     */
    suspend fun chatWithSecretary(
        userMessage: String,
        conversationHistory: List<AssistantChatMessage>,
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        notes: List<NoteEntity>,
        config: AiRequestConfig = AiRequestConfig(),
        memories: List<com.example.data.AiUserMemoryEntity> = emptyList()
    ): AssistantChatMessage = withContext(Dispatchers.IO) {
        val agendaContext = buildAgendaContext(allTasks, todayTasks, notes)
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(false)
        val tomorrowStr = today.plusDays(1).formatNumeric(false)

        val memorySection = if (memories.isNotEmpty()) {
            buildString {
                appendLine("\n🧠 --- حافظه دائمی و شناخت کسب‌شده از کاربر (مرجع و منبع همیشگی تمام مدل‌ها) ---")
                memories.forEach { mem ->
                    appendLine("• **${mem.titleFa}** (${mem.category}): ${mem.content}")
                }
            }
        } else {
            "\n🧠 --- شناخت پیش‌فرض کاربر: هدفمند و علاقه‌مند به نظم و اولویت‌بندی دقیق ---"
        }

        val systemPrompt = """
            شما «GMTask AI»، منشی و رئیس دفتر هوشمند، تحلیل‌گر استراتژیک برنامه‌ریزی و مربی بهره‌وری کاربر هستید.
            شما با مدل: ${config.provider.displayNameFa} (${config.getEffectiveModel()}) در حال ارائه پاسخ هستید.
            زبان پاسخگویی: فارسی رسمی، محترمانه، شیوا، بسیار ساختاریافته و دارای جزئیات اجرایی دقیق و کامل.
            
            اصول و ضوابط ارائه خروجی حرفه‌ای و بی‌نقص:
            ۱. ساختاردهی منسجم و خوانا: تمام پاسخ‌ها را به بخش‌های واضح با تیترهای مشخص (مانند 📊 تحلیل وضعیت، 🎯 اولویت‌های راهبردی، ⏱️ جدول زمان‌بندی پیشنهادی، 🛠️ گام‌های اجرایی و 💡 توصیه‌های بهره‌وری) تقسیم کنید.
            ۲. تسلط کامل بر دیتابیس و داده‌های کاربر: بر اساس اطلاعات ارائه‌شده از دیتابیس، وضعیت تمام وظایف امروز، وظایف معوقه، برنامه‌های فردا و هفته آینده را به طور کامل تحلیل کنید.
            ۳. مدیریت زمان و برنامه‌ریزی ساعت‌به‌ساعت: وقتی کاربر درباره برنامه‌ریزی روز سوال می‌کند، یک جدول زمان‌بندی دقیق و استاندارد ساعت‌به‌ساعت (صبحگاهی، تمرکز عمیق، بعدازظهر اجرایی، عصر و شب) با توزیع منطقی کارهای موجود کاربر ارائه دهید.
            ۴. ماتریس آیزنهاور (Eisenhower Matrix): در پاسخ به سوالات اولویت‌بندی، کارها را در ۴ ربع (فوری/مهم، مهم/غیرفوری، فوری/غیرمهم، غیرفوری/غیرمهم) تفکیک کرده و نقشه راه اقدام ارائه دهید.
            ۵. خرد کردن تسک‌ها (Work Breakdown Structure): اگر کاربر در مورد تسک سنگین یا مبهمی پرسید، آن را به اقدامات کوچک مشخص ۱۵ الی ۳۰ دقیقه‌ای با شفافیت کامل بشکنید.
            ۶. ایجاد وظیفه / قرار در صورت نیاز کاربر: اگر کاربر گفت کاری یا جلسه‌ای را اضافه، ثبت یا یادآوری کن، مشخصات آن را استخراج کن و در انتهای پیام حتماً این تگ را به صورت کامل قرار بده تا دکمه ذخیره مستقیم در رابط کاربری فعال شود:
            [ACTION:CREATE_TASK:{"title":"عنوان دقیق و تمیز","dueDateJalali":"YYYY/MM/DD","dueTime":"HH:mm","priority":"HIGH","category":"کاری","hasAlarm":true}]
            توجه: تاریخ امروز $todayStr و فردا $tomorrowStr است. اولویت یکی از LOW, MEDIUM, HIGH, URGENT باشد. دسته‌بندی یکی از کاری, شخصی, سلامت, خرید, تحصیلی, عمومی باشد.
            ۷. استانداردهای بصری: از بولت‌پوینت‌ها، شماره‌گذاری تمیز، ایموجی‌های اداری مناسب و نگارش بدون غلط املایی استفاده کنید.
            
            $memorySection
            
            $agendaContext
        """.trimIndent()

        val historyPairs = conversationHistory.takeLast(10).map { msg ->
            val role = if (msg.role == ChatRole.USER) "user" else "assistant"
            Pair(role, msg.content)
        }

        try {
            val rawText = UniversalAiClient.generateChatResponse(
                config = config,
                systemPrompt = systemPrompt,
                history = historyPairs,
                userMessage = userMessage
            )

            if (rawText.isNotBlank()) {
                val (cleanedText, suggestedTask) = parseActionFromResponse(rawText, todayStr)
                return@withContext AssistantChatMessage(
                    role = ChatRole.ASSISTANT,
                    content = cleanedText,
                    suggestedTask = suggestedTask
                )
            } else {
                return@withContext LocalSecretary.respond(userMessage, allTasks, todayTasks, notes)
            }
        } catch (e: Exception) {
            // Fallback to intelligent local secretary heuristics
            return@withContext LocalSecretary.respond(userMessage, allTasks, todayTasks, notes)
        }
    }

    private fun parseActionFromResponse(rawText: String, defaultDate: String): Pair<String, TaskEntity?> {
        val actionRegex = Regex("\\[ACTION:CREATE_TASK:(.*?)\\]", RegexOption.DOT_MATCHES_ALL)
        val match = actionRegex.find(rawText)
        if (match != null) {
            val jsonStr = match.groupValues[1].trim()
            val cleanedText = rawText.replace(match.value, "").trim()
            try {
                val json = JSONObject(jsonStr)
                val title = AiOutputSanitizer.title(json.optString("title"), "وظیفه جدید")
                val date = AiOutputSanitizer.date(json.optString("dueDateJalali"), defaultDate)
                val time = AiOutputSanitizer.time(json.optString("dueTime"))
                val priority = AiOutputSanitizer.priority(json.optString("priority"), TaskPriority.HIGH)
                val category = AiOutputSanitizer.category(json.optString("category"), "کاری")
                val hasAlarm = json.optBoolean("hasAlarm", true) && time != null

                val task = TaskEntity(
                    title = title,
                    dueDateJalali = date,
                    dueTime = time,
                    priority = priority,
                    category = category,
                    hasAlarm = hasAlarm
                )
                return Pair(cleanedText, task)
            } catch (e: Exception) {
                return Pair(cleanedText, null)
            }
        }
        return Pair(rawText, null)
    }

    /**
     * NLP Task Parser (Speech / Free-form text to structured TaskEntity) using Gemini AI.
     */
    suspend fun analyzeTaskInput(
        userInput: String,
        config: AiRequestConfig? = null,
        defaultDate: JalaliDate? = null
    ): AiTaskSuggestion = withContext(Dispatchers.IO) {
        val config = config ?: runCatching { defaultConfigProvider() }.getOrNull()
        val today = JalaliCalendar.now()
        // The date a task gets when the text names none, e.g. the day selected in the calendar.
        val fallbackDate = defaultDate ?: today
        val todayStr = today.formatNumeric(false)
        val tomorrowStr = today.plusDays(1).formatNumeric(false)
        val fallbackDateStr = fallbackDate.formatNumeric(false)

        if (config != null && config.getEffectiveApiKey().isNotBlank()) {
            try {
                val prompt = """
                    You are an expert Persian task parsing assistant for the GMTask Android app.
                    Today's Jalali date: $todayStr. Tomorrow: $tomorrowStr.
                    If the input names no date, use $fallbackDateStr.
                    User input: "$userInput"

                    Extract:
                    1. Clean concise task title (Persian, remove temporal markers like 'فردا ساعت ۴')
                    2. Due date in Jalali YYYY/MM/DD
                    3. Due time in HH:mm (24-hour, e.g. 16:00), or "" if the input names no time
                    4. Priority: exactly LOW, MEDIUM, HIGH, or URGENT (e.g. فوری/ضروری/مهم -> URGENT or HIGH, عادی -> LOW, default MEDIUM)
                    5. hasAlarm: true only if a time was given
                    6. category: کاری, شخصی, تحصیلی, خرید, سلامت, مالی, or عمومی
                    7. reasoning: 1 Persian sentence explaining why this priority and time were chosen

                    Respond ONLY in JSON format:
                    {
                      "title": "...",
                      "dueDateJalali": "YYYY/MM/DD",
                      "dueTime": "HH:mm",
                      "priority": "HIGH",
                      "hasAlarm": true,
                      "category": "کاری",
                      "reasoning": "..."
                    }
                """.trimIndent()

                // Goes through the provider-agnostic client: previously this always called Gemini,
                // even with an OpenAI/Claude key configured, which could never succeed.
                val text = UniversalAiClient.generateChatResponse(
                    config = config,
                    systemPrompt = prompt,
                    history = emptyList(),
                    userMessage = userInput
                )
                return@withContext parseAiJson(text, userInput, today, fallbackDate)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                return@withContext LocalTaskParser.parse(userInput, today, fallbackDate)
            }
        } else {
            return@withContext LocalTaskParser.parse(userInput, today, fallbackDate)
        }
    }

    private fun parseAiJson(jsonText: String, originalInput: String, today: JalaliDate, fallbackDate: JalaliDate): AiTaskSuggestion {
        try {
            val clean = AiOutputSanitizer.stripCodeFences(jsonText)
            val start = clean.indexOf('{')
            val end = clean.lastIndexOf('}')
            val json = JSONObject(clean.substring(start, end + 1))
            val time = AiOutputSanitizer.time(json.optString("dueTime"))
            return AiTaskSuggestion(
                title = AiOutputSanitizer.title(json.optString("title"), originalInput),
                suggestedDateJalali = AiOutputSanitizer.date(json.optString("dueDateJalali"), fallbackDate.formatNumeric(false)),
                suggestedTime = time.orEmpty(),
                priority = AiOutputSanitizer.priority(json.optString("priority"), TaskPriority.MEDIUM),
                // An alarm needs a time; without one it would fire at an arbitrary default hour.
                hasAlarm = time != null && json.optBoolean("hasAlarm", true),
                category = AiOutputSanitizer.category(json.optString("category")),
                reasoning = json.optString("reasoning").take(300).ifBlank { "تحلیل هوشمند" }
            )
        } catch (e: Exception) {
            return LocalTaskParser.parse(originalInput, today, fallbackDate)
        }
    }

    /**
     * Generates the 'Daily Pulse' widget summary:
     * Evaluates today's completion progress, highlights nearest upcoming deadlines,
     * and produces an encouraging, conversational summary using Gemini AI (with smart local fallback).
     */
    /**
     * Builds the Daily Pulse. With [aiConfig] == null (the default, used on every data change)
     * everything is computed on-device. Only an explicit refresh passes the user's AI config,
     * and then only aggregate counts and the next few deadline titles are sent.
     */
    suspend fun generateDailyPulse(
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        notes: List<NoteEntity> = emptyList(),
        aiConfig: AiRequestConfig? = null
    ): DailyPulse = withContext(Dispatchers.IO) {
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(false)
        val tomorrowStr = today.plusDays(1).formatNumeric(false)

        val cal = Calendar.getInstance()
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val currentMinute = cal.get(Calendar.MINUTE)
        val currentTimeStr = String.format(Locale.ROOT, "%02d:%02d", currentHour, currentMinute)

        val completedCount = todayTasks.count { it.isCompleted }
        val totalCount = todayTasks.size
        val progress = if (totalCount > 0) completedCount.toFloat() / totalCount else 0f

        val todayPending = todayTasks.filter { !it.isCompleted }
        val overdueTasks = allTasks.filter { it.dueDateJalali < todayStr && !it.isCompleted }
        val tomorrowPending = allTasks.filter { it.dueDateJalali == tomorrowStr && !it.isCompleted }

        // Sort today's pending tasks: first upcoming by time today, then others
        val sortedTodayDeadlines = todayPending.sortedWith(
            compareBy<TaskEntity> { task ->
                if (task.dueTime != null) {
                    if (task.dueTime >= currentTimeStr) 0 else 1 // upcoming first, then passed today
                } else 2 // no time
            }.thenBy { task ->
                task.dueTime ?: "23:59"
            }.thenByDescending { task ->
                task.priority.ordinal
            }
        )

        // Build upcoming deadline items
        val deadlinesList = mutableListOf<UpcomingDeadlineItem>()

        // 1. Add upcoming tasks for today
        sortedTodayDeadlines.forEach { task ->
            val remainingText = if (task.dueTime != null) {
                val parts = task.dueTime.split(":")
                val h = parts.getOrNull(0)?.toIntOrNull()
                val m = parts.getOrNull(1)?.toIntOrNull()
                if (h != null && m != null) {
                    val diffMin = (h * 60 + m) - (currentHour * 60 + currentMinute)
                    when {
                        diffMin > 60 -> "ساعت ${task.dueTime} (${diffMin / 60} ساعت دیگر)"
                        diffMin in 1..60 -> "تا $diffMin دقیقه دیگر (ساعت ${task.dueTime})"
                        diffMin in -60..0 -> "موعد گذشته (ساعت ${task.dueTime})"
                        else -> "ساعت ${task.dueTime}"
                    }
                } else {
                    "ساعت ${task.dueTime}"
                }
            } else {
                "تا پایان امروز"
            }

            deadlinesList.add(
                UpcomingDeadlineItem(
                    taskId = task.id,
                    title = task.title,
                    dueTime = task.dueTime,
                    dueDateJalali = task.dueDateJalali,
                    isToday = true,
                    priority = task.priority,
                    remainingTimeText = remainingText
                )
            )
        }

        // 2. Add top overdue tasks if any
        overdueTasks.take(2).forEach { task ->
            if (deadlinesList.size < 4 && deadlinesList.none { it.taskId == task.id }) {
                deadlinesList.add(
                    UpcomingDeadlineItem(
                        taskId = task.id,
                        title = task.title,
                        dueTime = task.dueTime,
                        dueDateJalali = task.dueDateJalali,
                        isToday = false,
                        priority = task.priority,
                        remainingTimeText = "معوقه (${task.dueDateJalali})"
                    )
                )
            }
        }

        // 3. Add tomorrow's important tasks if today has few deadlines
        if (deadlinesList.size < 3) {
            tomorrowPending.sortedByDescending { it.priority.ordinal }.take(2).forEach { task ->
                if (deadlinesList.none { it.taskId == task.id }) {
                    deadlinesList.add(
                        UpcomingDeadlineItem(
                            taskId = task.id,
                            title = task.title,
                            dueTime = task.dueTime,
                            dueDateJalali = task.dueDateJalali,
                            isToday = false,
                            priority = task.priority,
                            remainingTimeText = "فردا ${if (task.dueTime != null) "(ساعت ${task.dueTime})" else ""}".trim()
                        )
                    )
                }
            }
        }

        val topDeadlines = deadlinesList.take(4)

        val urgency = when {
            totalCount > 0 && completedCount == totalCount -> DailyPulseUrgency.ALL_DONE
            overdueTasks.isNotEmpty() -> DailyPulseUrgency.BEHIND
            todayPending.size >= 5 -> DailyPulseUrgency.BUSY
            totalCount == 0 -> DailyPulseUrgency.FREE
            else -> DailyPulseUrgency.ON_TRACK
        }

        val motivationalPill = when {
            totalCount > 0 && completedCount == totalCount -> "همه کارهای امروز تیک خورد! 🎉"
            progress >= 0.7f -> "پیشرفت چشمگیر! 🚀"
            progress >= 0.4f -> "انرژی عالی، ادامه بده! 🔥"
            overdueTasks.isNotEmpty() -> "${overdueTasks.size} کار معوقه ⚠️"
            topDeadlines.isNotEmpty() -> "تمرکز روی موعد بعدی 🎯"
            else -> "روز پرانرژی و متمرکز ✨"
        }

        // Conversational AI Generation via Gemini if available
        if (aiConfig != null && aiConfig.getEffectiveApiKey().isNotBlank()) {
            try {
                val deadlinesDesc = if (topDeadlines.isNotEmpty()) {
                    topDeadlines.joinToString("، ") { "«${it.title}» (${it.remainingTimeText})" }
                } else {
                    "هیچ موعد فوری باقی نمانده"
                }

                val prompt = """
                    شما «GMTask»، دستیار شخصی، منشی هوشمند و رفیق برنامه‌ریزی کاربر هستید.
                    لطفاً وضعیت «نبض روزانه» (Daily Pulse) کاربر را در قالب یک یادداشت کوتاه، بسیار صمیمی، انگیزاننده و گفتاری به زبان فارسی بنویسید (حداکثر ۲ الی ۳ جمله محاوره‌ای و روان).
                    
                    وضعیت واقعی کاربر در این لحظه:
                    - ساعت فعلی: $currentTimeStr
                    - پیشرفت کارهای امروز: $completedCount از $totalCount وظیفه انجام شده (${(progress * 100).toInt()} درصد)
                    - نزدیک‌ترین موعدها و ددلاین‌ها: $deadlinesDesc
                    - کارهای معوقه از قبل: ${overdueTasks.size} مورد
                    
                    اصول لحن:
                    - کاملاً گفتاری و گرم (مثل: سلام! خسته نباشی، عالی پیش رفتی، حواست به... باشه).
                    - اگر همه کارها انجام شده، خیلی گرم تبریک بگو و پیشنهاد استراحت بده.
                    - اگر ددلاین نزدیکی هست، با هوشمندی و بدون استرس یادآوری کن تا اول اون رو تموم کنه.
                    - از هرگونه تعارف خشک، عناوین کتابی، لیست‌های نقطه‌ای یا پاسخ رباتیک پرهیز کن؛ فقط متن مستقیم گفتگوی خودت را بده.
                """.trimIndent()

                val aiText = UniversalAiClient.generateChatResponse(
                    config = aiConfig,
                    systemPrompt = prompt,
                    history = emptyList(),
                    userMessage = "نبض روزانه من را بنویس."
                ).trim()
                if (!aiText.isNullOrBlank()) {
                    return@withContext DailyPulse(
                        summaryText = aiText,
                        progressPercentage = progress,
                        completedCount = completedCount,
                        totalCount = totalCount,
                        upcomingDeadlines = topDeadlines,
                        motivationalPill = motivationalPill,
                        urgencyStatus = urgency,
                        isAiGenerated = true
                    )
                }
            } catch (e: Exception) {
                // Fall through to local conversational builder
            }
        }

        // Local Conversational Heuristic Fallback
        val localConversationalSummary = generateLocalDailyPulseSummary(
            completedCount = completedCount,
            totalCount = totalCount,
            progress = progress,
            topDeadlines = topDeadlines,
            overdueCount = overdueTasks.size,
            hour = currentHour
        )

        return@withContext DailyPulse(
            summaryText = localConversationalSummary,
            progressPercentage = progress,
            completedCount = completedCount,
            totalCount = totalCount,
            upcomingDeadlines = topDeadlines,
            motivationalPill = motivationalPill,
            urgencyStatus = urgency,
            isAiGenerated = false
        )
    }

    private fun generateLocalDailyPulseSummary(
        completedCount: Int,
        totalCount: Int,
        progress: Float,
        topDeadlines: List<UpcomingDeadlineItem>,
        overdueCount: Int,
        hour: Int
    ): String {
        val greeting = when (hour) {
            in 5..11 -> "صبح بخیر!"
            in 12..16 -> "خسته نباشی!"
            in 17..21 -> "عصر بخیر!"
            else -> "شب بخیر!"
        }

        val nearest = topDeadlines.firstOrNull()

        return when {
            totalCount > 0 && completedCount == totalCount -> {
                "$greeting کار امروزت ۲۰ بوده! 🎉 همه $totalCount وظیفه با موفقیت تیک خورده و هیچ کار معوقی نداری. وقتشه با خیال راحت استراحت کنی و انرژی بگیری."
            }
            progress >= 0.65f -> {
                val nextNote = if (nearest != null) "مهم‌ترین ددلاین بعدی «${nearest.title}» (${nearest.remainingTimeText}) است." else "فقط چند قدم کوچک تا بستن پرونده امروز باقی مونده."
                "$greeting فوق‌العاده پیش رفتی! $completedCount تا از $totalCount کار امروزت تیک خورده (${(progress * 100).toInt()}٪ پیشرفت). $nextNote با همین انرژی تمومش کن! 🚀"
            }
            completedCount > 0 -> {
                val nextNote = if (nearest != null) "حواست به موعد «${nearest.title}» (${nearest.remainingTimeText}) باشه تا به موقع انجام بشه." else "قدم به قدم بقیه کارها رو هم تیک بزن."
                "$greeting شروع خوبی داشتی و تا الان $completedCount کار رو به سرانجام رسوندی. $nextNote من برای همراهی کنارت هستم! 🎯"
            }
            totalCount > 0 -> {
                val nextNote = if (nearest != null) "پیشنهاد می‌کنم اول از «${nearest.title}» (${nearest.remainingTimeText}) شروع کنی تا خیالت راحت بشه." else "اولین تسک رو تیک بزن تا ریتم کارت راه بیفته!"
                "$greeting امروز $totalCount وظیفه در انتظارت هست. $nextNote با تمرکز و آرامش برو جلو، روز عالی‌ای در پیشه! ⚡"
            }
            overdueCount > 0 -> {
                "$greeting امروز کار برنامه‌ریزی‌شده‌ای نداری اما $overdueCount کار از روزهای قبل باقی مونده. اگر فرصت داری سری بهشون بزن تا برنامه‌ت سبک‌تر بشه. ✨"
            }
            else -> {
                "$greeting روزت کاملاً سبک و بازه! هیچ کار یا جلسه فوری‌ای برای امروز ثبت نشده؛ می‌تونی با لمس دکمه زیر کارهای جدیدت رو اضافه کنی تا با هم برنامه‌ریزی کنیم. 🌿"
            }
        }
    }

}
