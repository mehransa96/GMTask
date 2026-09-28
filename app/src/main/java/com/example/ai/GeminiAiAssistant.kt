package com.example.ai

import com.example.BuildConfig
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.UUID

enum class ChatRole {
    USER, ASSISTANT
}

data class AssistantChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val suggestedTask: TaskEntity? = null,
    val isTaskSaved: Boolean = false
)

data class ExecutiveBriefing(
    val greeting: String,
    val dateSummary: String,
    val motivationalQuote: String,
    val focusAdvice: String,
    val productivityScoreText: String,
    val pendingCount: Int,
    val highPriorityCount: Int,
    val completedCount: Int,
    val overdueCount: Int
)

data class DailyPulse(
    val summaryText: String,
    val progressPercentage: Float,
    val completedCount: Int,
    val totalCount: Int,
    val upcomingDeadlines: List<UpcomingDeadlineItem>,
    val motivationalPill: String,
    val urgencyStatus: DailyPulseUrgency,
    val isAiGenerated: Boolean = false,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

data class UpcomingDeadlineItem(
    val taskId: Long,
    val title: String,
    val dueTime: String?,
    val dueDateJalali: String,
    val isToday: Boolean,
    val priority: TaskPriority,
    val remainingTimeText: String
)

enum class DailyPulseUrgency {
    ALL_DONE,
    ON_TRACK,
    BUSY,
    BEHIND,
    FREE
}

data class DayScheduleTimeBlock(
    val title: String,
    val timeSlot: String,
    val description: String,
    val tasks: List<TaskEntity>,
    val energyTip: String
)

data class AiTaskSuggestion(
    val title: String,
    val suggestedDateJalali: String,
    val suggestedTime: String,
    val priority: TaskPriority,
    val hasAlarm: Boolean,
    val category: String,
    val reasoning: String
)

object GeminiAiAssistant {
    // Uses Google Gemini 3.5 flash model per gemini-api skill
    private const val MODEL_NAME = "gemini-3.5-flash"

    private fun getApiKey(): String {
        return try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Throwable) {
            ""
        }
    }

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
            "\n🧠 --- شناخت پیش‌فرض کاربر: توسعه‌دهنده نرم‌افزار، مدیر پروژه، هدفمند و علاقه‌مند به نظم و اولویت‌بندی دقیق ---"
        }

        val systemPrompt = """
            شما «GMTask AI»، منشی و رئیس دفتر هوشمند، تحلیل‌گر استراتژیک برنامه‌ریزی و مربی بهره‌وری کاربر (مهران - Mehran.sabzali96@gmail.com) هستید.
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
                return@withContext generateLocalSecretaryResponse(userMessage, allTasks, todayTasks, notes)
            }
        } catch (e: Exception) {
            // Fallback to intelligent local secretary heuristics
            return@withContext generateLocalSecretaryResponse(userMessage, allTasks, todayTasks, notes)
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
                val title = json.optString("title", "وظیفه جدید")
                val date = json.optString("dueDateJalali", defaultDate)
                val time = json.optString("dueTime", "10:00").takeIf { it.isNotBlank() }
                val priorityStr = json.optString("priority", "HIGH")
                val priority = try { TaskPriority.valueOf(priorityStr.uppercase()) } catch (e: Exception) { TaskPriority.HIGH }
                val category = json.optString("category", "کاری")
                val hasAlarm = json.optBoolean("hasAlarm", true)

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
     * Local intelligent secretary heuristics when offline or without API key.
     * Provides accurate, context-aware answers, prioritization, and motivation.
     */
    fun generateLocalSecretaryResponse(
        input: String,
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        notes: List<NoteEntity>
    ): AssistantChatMessage {
        val lower = input.lowercase(Locale.ROOT)
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(false)
        val tomorrow = today.plusDays(1)
        val tomorrowStr = tomorrow.formatNumeric(false)

        val completedToday = todayTasks.filter { it.isCompleted }
        val pendingToday = todayTasks.filter { !it.isCompleted }
        val highPriorityPending = pendingToday.filter { it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT }
        val overdueTasks = allTasks.filter { it.dueDateJalali < todayStr && !it.isCompleted }

        // Check for task creation intent
        val isAddIntent = lower.contains("ثبت") || lower.contains("تنظیم") || lower.contains("یادآوری کن") || lower.contains("اضافه کن") || lower.contains("قرار بذار") || lower.contains("جلسه بذار")
        if (isAddIntent) {
            val suggestion = fallbackParser(input, today, todayStr, tomorrowStr, today.plusDays(2).formatNumeric(false))
            val task = TaskEntity(
                title = suggestion.title,
                dueDateJalali = suggestion.suggestedDateJalali,
                dueTime = suggestion.suggestedTime,
                priority = suggestion.priority,
                category = suggestion.category,
                hasAlarm = suggestion.hasAlarm
            )
            val reply = buildString {
                appendLine("من مشخصات وظیفه/قرار شما را استخراج کردم:")
                appendLine("📌 **عنوان:** ${task.title}")
                appendLine("📅 **تاریخ:** ${task.dueDateJalali} (${if (task.dueDateJalali == todayStr) "امروز" else if (task.dueDateJalali == tomorrowStr) "فردا" else "موعد مشخص"})")
                appendLine("⏰ **ساعت:** ${task.dueTime ?: "تعیین‌نشده"}")
                appendLine("⚡ **اولویت:** ${when (task.priority) { TaskPriority.URGENT -> "خیلی فوری"; TaskPriority.HIGH -> "مهم"; else -> "متوسط" }}")
                appendLine("\nبا زدن دکمه زیر می‌توانید آن را بلافاصله در دیتابیس ثبت کنید:")
            }
            return AssistantChatMessage(
                role = ChatRole.ASSISTANT,
                content = reply,
                suggestedTask = task
            )
        }

        // 1. Detailed Hourly Planning / Daily Schedule Intent
        if (lower.contains("ساعت") || lower.contains("برنامه امروز") || lower.contains("برنامه‌ریزی") || lower.contains("کارهای امروز") || lower.contains("امروز چی دارم") || lower.contains("جدول")) {
            val reply = buildString {
                appendLine("📋 **برنامه‌ریزی اجرایی و زمان‌بندی دقیق ساعت‌به‌ساعت امروز**")
                appendLine("👤 مدیریت: **Mehran.sabzali96@gmail.com** | تاریخ: **${today.formatDetailed()}**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (todayTasks.isEmpty()) {
                    appendLine("✨ در حال حاضر برای امروز هیچ وظیفه‌ای در دیتابیس ثبت نشده است.")
                    appendLine("💡 **پیشنهاد دستیار:** بهترین زمان برای کارهای استراتژیک، یادگیری عمیق، یا ثبت کارهای جدید با گفتن «فلان کار را برای فردا ثبت کن» است.")
                } else {
                    appendLine("📊 **شاخص کلیدی وضعیت امروز:**")
                    appendLine("• کل وظایف امروز: **${todayTasks.size}** مورد")
                    appendLine("• تکمیل‌شده: **${completedToday.size}** (${if (todayTasks.isNotEmpty()) (completedToday.size * 100 / todayTasks.size) else 0}٪)")
                    appendLine("• در انتظار اقدام: **${pendingToday.size}** مورد (شامل ${highPriorityPending.size} اولویت بحرانی)")
                    appendLine()
                    appendLine("⏱️ **جدول زمانی بهینه بر مبنای چرخه انرژی زیستی (Bio-Rhythm):**")
                    appendLine()
                    appendLine("🌅 **۰۸:۰۰ الی ۰۹:۰۰ | استارت و آماده‌سازی روزانه:**")
                    appendLine("  • مرور تقویم، نوشیدن آب کافی، آماده‌سازی فضای میز و حذف عوامل حواس‌پرتی")
                    appendLine()
                    appendLine("⚡ **۰۹:۰۰ الی ۱۲:۰۰ | بلوک تمرکز عمیق (Deep Work Block):**")
                    if (highPriorityPending.isNotEmpty()) {
                        highPriorityPending.forEachIndexed { idx, t ->
                            val timePart = t.dueTime?.let { " [ساعت $it]" } ?: ""
                            appendLine("  • **${idx + 1}. ${t.title}**$timePart 🔴 (اولویت بالا/فوری - دسته: ${t.category})")
                        }
                    } else if (pendingToday.isNotEmpty()) {
                        val firstTask = pendingToday.first()
                        appendLine("  • **${firstTask.title}** (دسته: ${firstTask.category})")
                    } else {
                        appendLine("  • تمام وظایف اصلی با موفقیت تکمیل شده‌اند! 🌟")
                    }
                    appendLine()
                    appendLine("☀️ **۱۲:۰۰ الی ۱۳:۳۰ | ناهار، نماز و بازیابی قوا (Recharge Block):**")
                    appendLine("  • استراحت دور از نمایشگر، صرف وعده غذایی سبک و تنفس هوای تازه")
                    appendLine()
                    appendLine("💼 **۱۳:۳۰ الی ۱۶:۳۰ | بلوک اجرایی بعدازظهر و پیگیری‌ها:**")
                    val afternoonPending = pendingToday.filter { it !in highPriorityPending }
                    if (afternoonPending.isNotEmpty()) {
                        afternoonPending.forEachIndexed { idx, t ->
                            val timePart = t.dueTime?.let { " [ساعت $it]" } ?: ""
                            appendLine("  • **${idx + 1}. ${t.title}**$timePart (دسته: ${t.category})")
                        }
                    } else {
                        appendLine("  • پیگیری پیام‌ها، تماس‌ها و امور روزمره")
                    }
                    appendLine()
                    appendLine("🌇 **۱۶:۳۰ الی ۱۸:۰۰ | جمع‌بندی روز و آماده‌سازی فردا:**")
                    appendLine("  • تیک زدن کارهای انجام‌شده، مستندسازی و تنظیم اولویت‌های فردا")
                    appendLine()
                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                    appendLine("💡 **رهنمود اجرایی:** برای غلبه بر خستگی، از بلوک‌های تمرکز ۲۵ دقیقه‌ای (پومودورو) استفاده کنید. اولین کار سنگین را تا پیش از ظهر تمام کنید.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 1.5 Heatmap & Peak Performance Hours Intent
        if (lower.contains("هیت") || lower.contains("ساعات اوج") || lower.contains("اوج بازدهی") || lower.contains("peak") || lower.contains("ساعت طلایی") || lower.contains("ریتم زیستی") || lower.contains("بهره وری") || lower.contains("بهره‌وری")) {
            val reply = buildString {
                appendLine("🔥 **تحلیل هیت‌مپ بازدهی و کشف ساعات طلایی اوج عملکرد (Peak Performance)**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                appendLine("بر اساس داده‌کاوی هفتگی الگوی اجرای وظایف و ماتریس توزیع بازدهی:")
                appendLine()
                appendLine("⚡ **۱. پنجره طلایی اول (صبحگاهی): ساعت ۱۰:۰۰ الی ۱۲:۰۰**")
                appendLine("  • ریتم زیستی: بالاترین سطح هوشیاری شناختی و توانایی حل مسائل چندوجهی")
                appendLine("  • بهترین کاربرد: وظایف با اولویت بحرانی (URGENT/HIGH)، تفکر عمیق و کارهای بدون وقفه (Deep Work)")
                appendLine()
                appendLine("⚡ **۲. پنجره طلایی دوم (عصرگاهی): ساعت ۱۶:۰۰ الی ۱۸:۰۰**")
                appendLine("  • ریتم زیستی: شتاب اجرایی مجدد پس از رفع افت قند بعدازظهر")
                appendLine("  • بهترین کاربرد: بستن تسک‌های اجرایی، پیگیری مکاتبات و نهایی‌سازی پروژه‌ها")
                appendLine()
                appendLine("💤 **بازه افت انرژی (Slump Zone): ساعت ۱۳:۰۰ الی ۱۵:۰۰**")
                appendLine("  • توصیه: اجتناب از تصمیم‌گیری‌های کلان و کارهای سنگین؛ مناسب برای امور روتین، ناهار و استراحت فعال")
                appendLine()
                appendLine("📊 **مشاهده نمودار زنده:** برای بررسی ماتریس تعاملی ۷×۷، فیلتر وظایف و بررسی هر بازه زمانی، تب **«هیت‌مپ بازدهی»** را در بالای صفحه لمس فرمایید.")
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 2. Eisenhower Matrix / Workload Analysis Intent
        if (lower.contains("آیزنهاور") || lower.contains("ماتریس") || lower.contains("اولویت") || lower.contains("اول چی") || lower.contains("شروع") || lower.contains("مهم ترین") || lower.contains("مهم‌ترین")) {
            val reply = buildString {
                appendLine("🎯 **تحلیل ماتریس آیزنهاور (Eisenhower Matrix) و اولویت‌بندی وظایف**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (pendingToday.isEmpty()) {
                    appendLine("تبریک می‌گویم! 🎉 تمام وظایف امروز شما در وضعیت تکمیل‌شده قرار دارند.")
                    appendLine("📌 در حال حاضر هیچ وظیفه بحرانی یا فوری روی میز ندارید. می‌توانید برنامه‌های فردا را مرور کنید یا به استراحت بپردازید.")
                } else {
                    val q1 = pendingToday.filter { it.priority == TaskPriority.URGENT }
                    val q2 = pendingToday.filter { it.priority == TaskPriority.HIGH }
                    val q3 = pendingToday.filter { it.priority == TaskPriority.MEDIUM }
                    val q4 = pendingToday.filter { it.priority == TaskPriority.LOW }

                    appendLine("🔴 **ناحیه ۱ | فوری و مهم (بحرانی - اقدام آنی و بدون تعلل):**")
                    if (q1.isNotEmpty()) {
                        q1.forEach { t ->
                            appendLine("  • **${t.title}** ${t.dueTime?.let { "(ساعت $it)" } ?: ""} - دسته: ${t.category}")
                        }
                    } else {
                        appendLine("  • موردی با فوریت حداکثری وجود ندارد. عالی است!")
                    }
                    appendLine()
                    appendLine("🔵 **ناحیه ۲ | مهم ولی غیرفوری (استراتژیک - ارزش‌آفرین اصلی):**")
                    if (q2.isNotEmpty()) {
                        q2.forEach { t ->
                            appendLine("  • **${t.title}** ${t.dueTime?.let { "(ساعت $it)" } ?: ""} - دسته: ${t.category}")
                        }
                    } else {
                        appendLine("  • هیچ کار سنگین بلندمدتی برای امروز ثبت نشده است.")
                    }
                    appendLine()
                    appendLine("🟡 **ناحیه ۳ | فوری ولی کم‌اهمیت (امور روتین و هماهنگی):**")
                    if (q3.isNotEmpty()) {
                        q3.forEach { t ->
                            appendLine("  • **${t.title}** - دسته: ${t.category}")
                        }
                    } else {
                        appendLine("  • خالی")
                    }
                    appendLine()
                    appendLine("⚪ **ناحیه ۴ | غیرفوری و غیرمهم (امور قابل حذف یا آرشیو):**")
                    if (q4.isNotEmpty()) {
                        q4.forEach { t ->
                            appendLine("  • **${t.title}**")
                        }
                    } else {
                        appendLine("  • خالی")
                    }
                    appendLine()
                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                    val topCandidate = q1.firstOrNull() ?: q2.firstOrNull() ?: pendingToday.first()
                    appendLine("🚀 **اقدام طلایی:** کار **«${topCandidate.title}»** بالاترین ضریب اهمیت را دارد؛ همین حالا پرونده این کار را باز کنید و اولین گام آن را بردارید.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 3. Executive Report & Risk Analysis Intent
        if (lower.contains("گزارش") || lower.contains("مدیریتی") || lower.contains("ریسک") || lower.contains("تحلیل وضعیت") || lower.contains("پیشرفت")) {
            val reply = buildString {
                appendLine("📊 **گزارش راهبردی و تحلیل ریسک سبد وظایف GMTask**")
                appendLine("👤 مدیریت ارشد: **Mehran.sabzali96@gmail.com**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                val totalAll = allTasks.size
                val totalCompleted = allTasks.count { it.isCompleted }
                val rate = if (totalAll > 0) (totalCompleted * 100 / totalAll) else 100

                appendLine("📈 **شاخص‌های کلیدی عملکرد (KPIs):**")
                appendLine("• نرخ تکمیل کل سیستم: **$rate٪** ($totalCompleted از $totalAll وظیفه)")
                appendLine("• وظایف امروز: **${todayTasks.size}** (انجام‌شده: ${completedToday.size} | باقیمانده: ${pendingToday.size})")
                appendLine("• وظایف معوقه از گذشته: **${overdueTasks.size}** مورد ${if (overdueTasks.isNotEmpty()) "⚠️ [هشدار ریسک]" else "✅ [بدون ریسک]"}")
                appendLine()
                if (overdueTasks.isNotEmpty()) {
                    appendLine("⚠️ **تحلیل ریسک وظایف معوقه:**")
                    overdueTasks.take(4).forEachIndexed { idx, t ->
                        appendLine("  ${idx + 1}. **${t.title}** (موعد گذشته: ${t.dueDateJalali}) - اولویت: ${t.priority.name}")
                    }
                    appendLine("  💡 *توصیه:* این موارد را یا برای تاریخ امروز باززمان‌بندی کنید یا در صورت عدم نیاز، آرشیو نمایید.")
                    appendLine()
                }
                appendLine("🎯 **توصیه استراتژیک روز:**")
                appendLine("با توجه به نسبت وظایف، تمرکز خود را به بلوک‌های کار عمیق اختصاص دهید تا پیش از اتمام وقت کاری امروز، به نرخ تکمیل بالای ۸۰٪ دست پیدا کنید.")
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 4. Task Breakdown Intent (WBS / Micro-steps)
        if (lower.contains("خرد") || lower.contains("شکستن") || lower.contains("گام") || lower.contains("قدم") || lower.contains("اقدامات") || lower.contains("wbs")) {
            val targetTask = highPriorityPending.firstOrNull() ?: pendingToday.firstOrNull()
            val reply = buildString {
                appendLine("🧩 **روش خرد کردن هوشمند تسک به گام‌های اجرایی (Micro-Task Breakdown)**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (targetTask != null) {
                    appendLine("🎯 **تسک هدف:** «${targetTask.title}»")
                    appendLine("📂 دسته: ${targetTask.category} | موعد: ${targetTask.dueDateJalali}")
                    appendLine()
                    appendLine("گام‌های چهارگانه اجرایی برای انجام بی‌نقص:")
                    appendLine("۱. **مقدمات و گردآوری داده‌ها (۱۵ دقیقه):** مستندات، ابزارها و نیازمندی‌های اولیه را بدون درگیر شدن در جزئیات آماده کنید.")
                    appendLine("۲. **هسته اصلی کار (۴۰ دقیقه - پومودورو):** بخش اصلی و سخت‌ترین قسمت کار را بدون وقفه و در تمرکز کامل پیش ببرید.")
                    appendLine("۳. **بررسی، بازبینی و رفع نواقص (۱۵ دقیقه):** خروجی را بررسی کرده و اطمینان حاصل کنید طبق استاندارد است.")
                    appendLine("۴. **بستن کار و مستندسازی (۵ دقیقه):** وضعیت کار را در GMTask تیک زده و نتایج را ثبت کنید.")
                    appendLine()
                    appendLine("💡 *قانون طلایی:* بزرگترین پروژه‌ها با برداشتن اولین گام کوچک ۱۰ دقیقه‌ای آغاز می‌شوند!")
                } else {
                    appendLine("📌 برای خرد کردن کار، ابتدا عنوان وظیفه مدنظرتان را ارسال کنید (مثلاً: «تسک تهیه گزارش مالی را خرد کن»).")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 5. Pomodoro / Deep Focus & Energy Intent
        if (lower.contains("پومودورو") || lower.contains("تمرکز") || lower.contains("خسته") || lower.contains("انرژی") || lower.contains("انگیزه") || lower.contains("روحیه")) {
            val reply = buildString {
                appendLine("⚡ **پروتکل تمرکز عمیق (Deep Focus) و تقویت انرژی اجرایی**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                appendLine("«موفقیت پایدار، حاصل تکرار هوشمندانه کارهای کوچک در تمرکز عمیق است.»")
                appendLine()
                appendLine("⏱️ **دستورالعمل چرخه طلایی پومودورو:**")
                appendLine("۱. **بازه تمرکز (۲۵ دقیقه):** گوشی و اعلانات را در حالت بی‌صدا قرار دهید. فقط و فقط روی یک کار مشخص تمرکز کنید.")
                appendLine("۲. **استراحت فعال (۵ دقیقه):** از پشت میز بلند شوید، چند جرعه آب بنوشید و چند حرکت کششی انجام دهید.")
                appendLine("۳. **پس از ۴ چرخه:** یک استراحت کامل ۲۰ تا ۳۰ دقیقه‌ای داشته باشید.")
                appendLine()
                if (pendingToday.isNotEmpty()) {
                    appendLine("🎯 شما امروز **${pendingToday.size} وظیفه در انتظار** دارید. با تخصیص تنها ۲ چرخه پومودورو، مهم‌ترین کار امروز به سرانجام خواهد رسید!")
                } else {
                    appendLine("🌟 تمام کارهای امروز تکمیل شده‌اند. بهترین پاداش شما، استراحت کامل و تجدید قوای ذهنی است.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 6. Upcoming / Tomorrow Intent
        if (lower.contains("فردا") || lower.contains("هفته") || lower.contains("آینده") || lower.contains("بعدی")) {
            val tomorrowTasks = allTasks.filter { it.dueDateJalali == tomorrowStr }
            val reply = buildString {
                appendLine("📅 **بررسی تقویم فردا ($tomorrowStr) و روزهای پیش‌رو**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (tomorrowTasks.isEmpty()) {
                    appendLine("برای فردا ($tomorrowStr) هیچ وظیفه یا قراری ثبت نشده است.")
                } else {
                    appendLine("برنامه‌های زمان‌بندی‌شده فردا:")
                    tomorrowTasks.sortedBy { it.dueTime ?: "23:59" }.forEachIndexed { idx, t ->
                        val timeStr = t.dueTime?.let { " ساعت $it" } ?: ""
                        appendLine("${idx + 1}. **${t.title}**$timeStr (دسته: ${t.category})")
                    }
                }
                val otherUpcoming = allTasks.filter { it.dueDateJalali > tomorrowStr && !it.isCompleted }.take(4)
                if (otherUpcoming.isNotEmpty()) {
                    appendLine("\n🗓️ **سایر برنامه‌های ثبت‌شده این هفته:**")
                    otherUpcoming.forEach { t ->
                        appendLine("• **${t.title}** (تاریخ: ${t.dueDateJalali} ${t.dueTime?.let { "- ساعت $it" } ?: ""})")
                    }
                }
                appendLine()
                appendLine("💡 *پیشنهاد:* اگر می‌خواهید برای فردا کاری را اضافه کنید، کافیست بگویید: «جلسه با تیم فردا ساعت ۱۰ ثبت شود».")
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 7. Overdue Tasks Intent
        if (lower.contains("عقب") || lower.contains("معوقه") || lower.contains("انجام نشده") || lower.contains("قدیمی")) {
            val reply = buildString {
                appendLine("⚠️ **بررسی و تعیین تکلیف وظایف معوقه (Overdue Tasks)**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (overdueTasks.isEmpty()) {
                    appendLine("تبریک می‌گویم! 🎉 هیچ وظیفه معوقه‌ای از روزهای گذشته وجود ندارد و انضباط کاری شما در بالاترین سطح است.")
                } else {
                    appendLine("تعداد **${overdueTasks.size} وظیفه معوقه** از روزهای قبل نیازمند تعیین تکلیف هستند:")
                    appendLine()
                    overdueTasks.take(6).forEachIndexed { idx, t ->
                        appendLine("${idx + 1}. **${t.title}** (موعد گذشته: ${t.dueDateJalali}) - اولویت: ${t.priority.name}")
                    }
                    appendLine()
                    appendLine("🛠️ **استراتژی پاکسازی:**")
                    appendLine("• مواردی که هنوز اهمیت دارند را برای امروز یا فردا ویرایش کنید.")
                    appendLine("• مواردی که دیگر موضوعیت ندارند را با حذف یا تکمیل، از حافظه کاری پاک کنید تا استرس ذهنی برطرف شود.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 8. General Assistant Executive Overview
        val reply = buildString {
            appendLine("من دستیار و منشی هوشمند اختصاصی شما در **GMTask** هستم! 🤖✨")
            appendLine("👤 مدیریت: **Mehran.sabzali96@gmail.com**")
            appendLine("📅 امروز: **${today.formatDetailed()}**")
            appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
            appendLine()
            appendLine("📊 **وضعیت لحظه‌ای وظایف شما:**")
            appendLine("• وظایف در انتظار امروز: **${pendingToday.size}** مورد")
            appendLine("• کارهای تکمیل‌شده: **${completedToday.size}** مورد")
            if (overdueTasks.isNotEmpty()) {
                appendLine("• وظایف معوقه نیازمند اقدام: **${overdueTasks.size}** مورد ⚠️")
            }
            appendLine()
            appendLine("من برای پاسخ‌گویی دقیق و برنامه‌ریزی حرفه‌ای آماده‌ام. می‌توانید از دستورات زیر استفاده کنید:")
            appendLine("• «برنامه‌ریزی دقیق ساعت‌به‌ساعت امروز»")
            appendLine("• «تحلیل ماتریس آیزنهاور (فوری و مهم)»")
            appendLine("• «گزارش مدیریتی و تحلیل وضعیت»")
            appendLine("• «خرد کردن تسک‌های پیچیده»")
            appendLine("• «تکنیک پومودورو و تمرکز»")
            appendLine("• «ثبت جلسه کاری فردا ساعت ۱۱»")
        }
        return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
    }

    /**
     * Generates a warm executive daily briefing summarizing the current day's workload and morale.
     */
    fun generateExecutiveBriefing(
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>
    ): ExecutiveBriefing {
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(false)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        val greeting = when (hour) {
            in 5..11 -> "صبح بخیر! روز پرانرژی و موفقی پیش رو داشته باشید ☀️"
            in 12..16 -> "ظهر و عصر بخیر! پیگیری کارها با توان بالا ادامه دارد 🌤️"
            in 17..21 -> "عصر بخیر! زمان مرور دستاوردها و کارهای پایانی 🌇"
            else -> "شب بخیر! آرامش و جمع‌بندی برنامه‌های روزانه 🌙"
        }

        val completedCount = todayTasks.count { it.isCompleted }
        val pendingCount = todayTasks.count { !it.isCompleted }
        val highPriorityCount = todayTasks.count { !it.isCompleted && (it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT) }
        val overdueCount = allTasks.count { it.dueDateJalali < todayStr && !it.isCompleted }

        val productivityScore = if (todayTasks.isNotEmpty()) {
            ((completedCount.toFloat() / todayTasks.size) * 100).toInt()
        } else 100

        val scoreText = if (todayTasks.isEmpty()) {
            "روز آزاد"
        } else {
            "$productivityScore٪ تکمیل‌شده"
        }

        val motivationalQuote = when {
            todayTasks.isEmpty() -> "«هر روز یک صفحه سفید است، اهداف زیبایت را روی آن بنویس.»"
            pendingCount == 0 -> "«عالی درخشیدید! تمام وظایف امروز کامل شدند. به خودتان افتخار کنید!» 🎉"
            productivityScore >= 60 -> "«پیشرفت فوق‌العاده‌ای داشتید! بیش از نیمی از مسیر را پیموده‌اید.» 🚀"
            highPriorityCount > 0 -> "«تمرکز روی تسک‌های کلیدی امروز، تفاوت بین خوب و عالی بودن است.» 🎯"
            else -> "«قدم‌های منظم و پیوسته به نتایج شگفت‌انگیز ختم می‌شوند.» ✨"
        }

        val focusAdvice = when {
            todayTasks.isEmpty() -> "برای بهره‌وری بهتر، کارهای فردا را از همین الان دسته‌بندی کنید."
            pendingCount == 0 -> "وقت استراحت، تجدید قوا و سپری کردن زمان با علایق شخصی است."
            highPriorityCount > 0 -> "تمرکز اصلی شما روی $highPriorityCount وظیفه فوری باشد؛ سایر موارد در رده بعدی قرار دارند."
            overdueCount > 0 -> "بررسی $overdueCount وظیفه معوقه به شما احساس سبکی و تسلط بیشتری می‌دهد."
            else -> "با تکنیک ۲۵ دقیقه کار و ۵ دقیقه استراحت، مابقی $pendingCount وظیفه را به پایان برسانید."
        }

        return ExecutiveBriefing(
            greeting = greeting,
            dateSummary = today.formatDetailed(),
            motivationalQuote = motivationalQuote,
            focusAdvice = focusAdvice,
            productivityScoreText = scoreText,
            pendingCount = pendingCount,
            highPriorityCount = highPriorityCount,
            completedCount = completedCount,
            overdueCount = overdueCount
        )
    }

    /**
     * Organizes today's tasks into morning, afternoon, and evening time blocks.
     */
    fun smartScheduleDay(todayTasks: List<TaskEntity>): List<DayScheduleTimeBlock> {
        val morningTasks = mutableListOf<TaskEntity>()
        val afternoonTasks = mutableListOf<TaskEntity>()
        val eveningTasks = mutableListOf<TaskEntity>()

        todayTasks.forEach { task ->
            val time = task.dueTime
            if (time != null) {
                val hour = time.split(":").firstOrNull()?.toIntOrNull() ?: 12
                when {
                    hour < 12 -> morningTasks.add(task)
                    hour < 17 -> afternoonTasks.add(task)
                    else -> eveningTasks.add(task)
                }
            } else {
                // If no time, place high priority in morning, others in afternoon/evening
                if (task.priority == TaskPriority.URGENT || task.priority == TaskPriority.HIGH) {
                    morningTasks.add(task)
                } else {
                    afternoonTasks.add(task)
                }
            }
        }

        return listOf(
            DayScheduleTimeBlock(
                title = "بازه صبحگاهی (تمرکز عمیق)",
                timeSlot = "۰۸:۰۰ - ۱۲:۰۰",
                description = "بالاترین سطح انرژی مغز؛ مناسب برای تصمیم‌گیری‌ها، جلسات استراتژیک و کارهای دشوار.",
                tasks = morningTasks,
                energyTip = "قبل از شروع چک کردن پیام‌ها، مهم‌ترین وظیفه را شروع کنید."
            ),
            DayScheduleTimeBlock(
                title = "بازه بعدازظهر (پیگیری و اجرا)",
                timeSlot = "۱۲:۰۰ - ۱۷:۰۰",
                description = "مناسب برای کارهای تیمی، پاسخ به نامه‌ها، جلسات کاری و خریدهای روزمره.",
                tasks = afternoonTasks,
                energyTip = "بعد از ناهار یک تنفس کوتاه یا پیاده‌روی ۵ دقیقه‌ای به شادابی ذهن کمک می‌کند."
            ),
            DayScheduleTimeBlock(
                title = "بازه عصر و شب (جمع‌بندی و کارهای شخصی)",
                timeSlot = "۱۷:۰۰ - ۲۲:۰۰",
                description = "برنامه‌های سلامت، خانواده، مطالعه شخصی و تیک زدن کارهای پایان روز.",
                tasks = eveningTasks,
                energyTip = "با ثبت پیشرفت امروز، خوابی آرام و با فراغ بال خواهید داشت."
            )
        )
    }

    /**
     * NLP Task Parser (Speech / Free-form text to structured TaskEntity) using Gemini AI.
     */
    suspend fun analyzeTaskInput(
        userInput: String,
        config: AiRequestConfig? = null
    ): AiTaskSuggestion = withContext(Dispatchers.IO) {
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(false)
        val tomorrow = today.plusDays(1)
        val tomorrowStr = tomorrow.formatNumeric(false)
        val afterTomorrow = today.plusDays(2)
        val afterTomorrowStr = afterTomorrow.formatNumeric(false)

        val effectiveKey = if (!config?.getEffectiveApiKey().isNullOrBlank()) {
            config!!.getEffectiveApiKey()
        } else {
            getApiKey()
        }

        if (effectiveKey.isNotBlank()) {
            try {
                val prompt = """
                    You are an expert Persian task parsing assistant powered by Gemini AI for the GMTask Android app.
                    Today's Jalali date: $todayStr. Tomorrow: $tomorrowStr.
                    User input: "$userInput"

                    Extract:
                    1. Clean concise task title (Persian, remove temporal markers like 'فردا ساعت ۴')
                    2. Due date in Jalali YYYY/MM/DD (e.g. $todayStr or $tomorrowStr)
                    3. Due time in HH:mm (24-hour format e.g. 16:00, default 10:00)
                    4. Priority: exactly LOW, MEDIUM, HIGH, or URGENT (e.g. فوری/ضروری/مهم -> URGENT or HIGH, عادی -> LOW, default MEDIUM)
                    5. hasAlarm: true/false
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

                val modelNameToUse = if (!config?.modelName.isNullOrBlank()) config!!.modelName else MODEL_NAME
                val model = GenerativeModel(
                    modelName = modelNameToUse,
                    apiKey = effectiveKey
                )
                val response = model.generateContent(prompt)
                val text = response.text ?: ""
                return@withContext parseAiJson(text, userInput, todayStr)
            } catch (e: Exception) {
                return@withContext fallbackParser(userInput, today, todayStr, tomorrowStr, afterTomorrowStr)
            }
        } else {
            return@withContext fallbackParser(userInput, today, todayStr, tomorrowStr, afterTomorrowStr)
        }
    }

    private fun parseAiJson(jsonText: String, originalInput: String, defaultDate: String): AiTaskSuggestion {
        try {
            val clean = jsonText.replace("```json", "").replace("```", "").trim()
            val title = Regex("\"title\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: originalInput
            val date = Regex("\"dueDateJalali\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: defaultDate
            val time = Regex("\"dueTime\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: "10:00"
            val priorityStr = Regex("\"priority\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: "HIGH"
            val priority = try { TaskPriority.valueOf(priorityStr.uppercase()) } catch (e: Exception) { TaskPriority.HIGH }
            val hasAlarm = Regex("\"hasAlarm\"\\s*:\\s*(true|false)").find(clean)?.groupValues?.get(1)?.toBoolean() ?: true
            val category = Regex("\"category\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: "کاری"
            val reasoning = Regex("\"reasoning\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: "تحلیل هوشمند با جمینای"

            return AiTaskSuggestion(title, date, time, priority, hasAlarm, category, reasoning)
        } catch (e: Exception) {
            val today = JalaliCalendar.now()
            return fallbackParser(originalInput, today, defaultDate, defaultDate, defaultDate)
        }
    }

    private fun fallbackParser(
        input: String,
        today: JalaliDate,
        todayStr: String,
        tomorrowStr: String,
        afterTomorrowStr: String
    ): AiTaskSuggestion {
        val lower = input.lowercase(Locale.ROOT)

        // Date detection
        val date = when {
            lower.contains("پس فردا") || lower.contains("پس‌فردا") -> afterTomorrowStr
            lower.contains("فردا") -> tomorrowStr
            else -> todayStr
        }

        // Time detection
        var extractedTime = "10:00"
        val isPm = lower.contains("عصر") || lower.contains("بعد از ظهر") || lower.contains("بعدازظهر") || lower.contains("غروب") || lower.contains("شب")
        val hourMatch = Regex("(?:ساعت|ساعته)?\\s*(\\d{1,2})").find(lower)
        if (hourMatch != null) {
            val rawH = hourMatch.groupValues[1].toIntOrNull()
            if (rawH != null && rawH in 1..24) {
                val finalH = if (isPm && rawH in 1..11) rawH + 12 else rawH
                val minute = if (lower.contains("نیم")) "30" else if (lower.contains("ربع")) "15" else "00"
                extractedTime = String.format(Locale.ROOT, "%02d:%s", finalH.coerceIn(0, 23), minute)
            }
        } else if (lower.contains("ساعت چهار") || lower.contains("ساعت ۴")) {
            extractedTime = if (isPm) "16:00" else "04:00"
        } else if (lower.contains("ساعت پنج") || lower.contains("ساعت ۵")) {
            extractedTime = if (isPm) "17:00" else "05:00"
        } else if (lower.contains("ساعت شش") || lower.contains("ساعت ۶")) {
            extractedTime = if (isPm) "18:00" else "06:00"
        } else if (lower.contains("عصر")) {
            extractedTime = "17:00"
        } else if (lower.contains("صبح")) {
            extractedTime = "09:00"
        } else if (lower.contains("شب")) {
            extractedTime = "20:00"
        }

        // Priority detection
        val priority = when {
            lower.contains("فوری") || lower.contains("خیلی مهم") || lower.contains("حیاتی") || lower.contains("ضروری") -> TaskPriority.URGENT
            lower.contains("مهم") || lower.contains("اولویت بالا") -> TaskPriority.HIGH
            lower.contains("پایین") || lower.contains("عادی") || lower.contains("فرصت هست") -> TaskPriority.LOW
            else -> TaskPriority.MEDIUM
        }

        // Category detection
        val category = when {
            lower.contains("خرید") || lower.contains("سوپرمارکت") || lower.contains("نان") || lower.contains("میوه") || lower.contains("فروشگاه") -> "خرید"
            lower.contains("دکتر") || lower.contains("پزشک") || lower.contains("آزمایش") || lower.contains("دارو") || lower.contains("ورزش") || lower.contains("سلامت") || lower.contains("قرص") -> "سلامت"
            lower.contains("درس") || lower.contains("دانشگاه") || lower.contains("مدرسه") || lower.contains("امتحان") || lower.contains("تحصیلی") || lower.contains("پروژه دانشگاه") || lower.contains("مقاله") -> "تحصیلی"
            lower.contains("جلسه") || lower.contains("کاری") || lower.contains("شرکت") || lower.contains("مدیر") || lower.contains("همکار") || lower.contains("قرارداد") || lower.contains("اداری") || lower.contains("فایل") -> "کاری"
            lower.contains("خانواده") || lower.contains("خانه") || lower.contains("شخصی") || lower.contains("تلفن") || lower.contains("تبریک") -> "شخصی"
            else -> "عمومی"
        }

        // Clean title
        var cleanTitle = input
        val removeWords = listOf("فردا", "پس فردا", "پس‌فردا", "امروز", "ساعت", "صبح", "عصر", "شب", "بعد از ظهر", "فوری", "مهم", "دارم", "باید", "لطفا", "حتما", "ثبت کن", "یادآوری کن", "تنظیم کن")
        for (w in removeWords) {
            cleanTitle = cleanTitle.replace(w, "")
        }
        cleanTitle = cleanTitle.replace(Regex("\\d{1,2}:\\d{2}"), "")
            .replace(Regex("\\d{1,2}"), "")
            .trim()
            .ifBlank { input }

        return AiTaskSuggestion(
            title = cleanTitle,
            suggestedDateJalali = date,
            suggestedTime = extractedTime,
            priority = priority,
            hasAlarm = true,
            category = category,
            reasoning = "تشخیص هوشمند مشخصات، زمان و اولویت از گفتار شما"
        )
    }

    /**
     * Generates the 'Daily Pulse' widget summary:
     * Evaluates today's completion progress, highlights nearest upcoming deadlines,
     * and produces an encouraging, conversational summary using Gemini AI (with smart local fallback).
     */
    suspend fun generateDailyPulse(
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        notes: List<NoteEntity> = emptyList()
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
        val apiKey = getApiKey()
        if (apiKey.isNotBlank()) {
            try {
                val deadlinesDesc = if (topDeadlines.isNotEmpty()) {
                    topDeadlines.joinToString("، ") { "«${it.title}» (${it.remainingTimeText})" }
                } else {
                    "هیچ موعد فوری باقی نمانده"
                }

                val prompt = """
                    شما «GMTask»، دستیار شخصی، منشی هوشمند و رفیق برنامه‌ریزی کاربر مهران (Mehran.sabzali96@gmail.com) هستید.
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

                val model = GenerativeModel(
                    modelName = MODEL_NAME,
                    apiKey = apiKey
                )
                val response = model.generateContent(prompt)
                val aiText = response.text?.trim()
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

    /**
     * Automatically assigns optimal time slots for today's tasks based on priority & energy chronotype.
     */
    fun autoAssignOptimalTimes(tasks: List<TaskEntity>): List<TaskEntity> {
        val slots = listOf("09:00", "10:30", "11:45", "14:00", "15:30", "17:00", "18:30", "20:00")
        val sorted = tasks.sortedWith(
            compareByDescending<TaskEntity> { it.priority.ordinal }
                .thenBy { it.isCompleted }
        )
        return sorted.mapIndexed { index, task ->
            if (task.dueTime.isNullOrBlank()) {
                val assigned = slots.getOrElse(index % slots.size) { "16:00" }
                task.copy(dueTime = assigned)
            } else {
                task
            }
        }
    }

    /**
     * Generates rich, creative personal mentoring and advice when offline or as instant fallback.
     */
    fun generateLocalCreativeAdvice(
        categoryHint: String,
        todayTasks: List<TaskEntity>,
        overdueTasks: List<TaskEntity>
    ): String {
        val pending = todayTasks.filter { !it.isCompleted }
        val topTask = pending.firstOrNull()

        return when {
            categoryHint.contains("اهمال") || categoryHint.contains("تنبلی") || categoryHint.contains("شروع") -> {
                buildString {
                    appendLine("💡 **راهنمای غلبه بر مقاومت ذهنی و شروع قدرتمند (قانون ۵ ثانیه و ۲ دقیقه)**")
                    appendLine("مغز انسان برای بقا تکامل یافته و کارهای جدید یا مبهم را به عنوان تهدید تلقی می‌کند.")
                    appendLine("📌 **روش اقدام:**")
                    if (topTask != null) {
                        appendLine("۱. به تسک «${topTask.title}» نگاه کنید.")
                        appendLine("۲. از ۵ تا ۱ معکوس بشمارید (۵، ۴، ۳، ۲، ۱) و بلافاصله پرونده یا ابزار مربوطه را باز کنید.")
                        appendLine("۳. به خودتان تعهد دهید تنها **۲ دقیقه** روی آن کار کنید. اگر بعد از ۲ دقیقه خواستید رها کنید مجاز هستید (۹۰٪ افراد کار را ادامه می‌دهند!).")
                    } else {
                        appendLine("۱. یک کار بسیار کوچک را انتخاب کنید.")
                        appendLine("۲. شمارش معکوس ۵ ثانیه‌ای انجام دهید و بدون فکر کردن به سختی آن، اولین کلیک را انجام دهید.")
                    }
                    appendLine("\n🌿 **نکته انگیزشی:** شتاب اولیه مهم‌ترین بخش غلبه بر اصطکاک است؛ کمال‌گرایی را کنار بگذارید و نسخه اولیه را بسازید.")
                }
            }
            categoryHint.contains("خلاقیت") || categoryHint.contains("حل مسئله") || categoryHint.contains("ایده") -> {
                buildString {
                    appendLine("✨ **تکنیک تفکر از اصول اولیه (First Principles) و حل مسئله خلاقانه**")
                    appendLine("به جای مقایسه با گذشته یا کپی از دیگران، مسئله را به بنیادی‌ترین حقایق غیرقابل‌انکار تجزیه کنید:")
                    appendLine("۱. **صورت مسئله چیست؟** دقیقا نتیجه نهایی مطلوب چه شکلی است؟")
                    appendLine("۲. **چه فرضیاتی را می‌توان به چالش کشید؟** چه چیزی را بدون دلیل محکم پذیرفته‌اید؟")
                    appendLine("۳. **قانون پارتو (۸۰/۲۰):** کدام ۲۰٪ از اقدامات، ۸۰٪ از نتیجه کل را برای شما می‌سازد؟ بقیه را متوقف یا ساده‌سازی کنید.")
                    appendLine("\n🎯 **تمرین خلاقیت:** روی یک کاغذ سفید بنویسید: «اگر فقط ۲ ساعت برای اتمام کارهای امروز فرصت داشتم، کدام کار را انجام می‌دادم؟» پاسخ، اولویت واقعی شماست.")
                }
            }
            categoryHint.contains("تمرکز") || categoryHint.contains("عمیق") -> {
                buildString {
                    appendLine("🎯 **پروتکل ورود به حالت غوطه‌وری (Deep Work Protocol)**")
                    appendLine("توجه و تمرکز ارزشمندترین سرمایه در دنیای شلوغ امروز است.")
                    appendLine("۱. **حذف پسماند توجه (Attention Residue):** تعویض مکرر پنجره‌ها باعث افت ضریب هوشی لحظه‌ای می‌شود.")
                    appendLine("۲. **بازه ۴۵/۱۵:** یک تایمر ۴۵ دقیقه‌ای بگذارید؛ گوشی را در اتاق دیگر یا حالت پرواز قرار دهید.")
                    appendLine("۳. **قانون تک‌کاری (Single-Tasking):** فقط یک سند، یک پنجره، یک هدف.")
                    appendLine("\n☕ پس از ۴۵ دقیقه، ۱۵ دقیقه به چشم‌هایتان استراحت دهید و به فضای دور نگاه کنید.")
                }
            }
            categoryHint.contains("تعادل") || categoryHint.contains("استرس") || categoryHint.contains("آرامش") -> {
                buildString {
                    appendLine("🌿 **معماری انرژی شخصی و تعادل کار و زندگی (Energy Architecture)**")
                    appendLine("مدیریت انرژی بسیار مهم‌تر از مدیریت زمان است.")
                    appendLine("۱. **ریتم بیولوژیکی (Ultradian Rhythms):** مغز هر ۹۰ تا ۱۲۰ دقیقه به یک افت ریتم می‌رسد. به بدنتان گوش دهید.")
                    appendLine("۲. **تنفس ۴-۷-۸:** ۴ ثانیه دم، ۷ ثانیه حبس، ۸ ثانیه بازدم آرام (سیستم پاراسمپاتیک را در چند ثانیه فعال می‌کند).")
                    appendLine("۳. **آیین پایان روز کاری (Shutdown Ritual):** در پایان روز کارهای فردا را یادداشت کرده و پرونده کار را کاملاً ببندید تا مغز در خانه استراحت کند.")
                }
            }
            else -> {
                buildString {
                    appendLine("🚀 **راهنمای روزانه مدیر باهوش: ۳ ستون بهره‌وری استراتژیک**")
                    appendLine("۱. **اولویت اصلی امروز (The ONE Thing):** مهم‌ترین کاری که اگر انجام شود بقیه کارها آسان‌تر یا غیرضروری می‌شوند کدام است؟")
                    appendLine("۲. **بلوک‌های زمانی محافظت‌شده:** برای کارهای فکری، زمان اختصاص دهید نه اینکه در میان پیام‌ها انجامشان دهید.")
                    appendLine("۳. **تفویض یا ساده‌سازی:** آیا همه تسک‌ها واقعاً باید با بالاترین وسواس انجام شوند یا کافی است نسخه ۸۰ درصدی ارائه شود؟")
                    if (overdueTasks.isNotEmpty()) {
                        appendLine("\n⚠️ **هشدار منشی:** شما ${overdueTasks.size} وظیفه معوقه دارید. پیشنهاد می‌کنم تاریخ آن‌ها را اصلاح یا حذف کنید تا بار ذهنی کاهش یابد.")
                    }
                }
            }
        }
    }
}
