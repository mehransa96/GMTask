package com.example.ai

import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    suspend fun analyzeTaskInput(userInput: String): AiTaskSuggestion = withContext(Dispatchers.IO) {
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(persianDigits = false)
        val tomorrow = today.plusDays(1)
        val tomorrowStr = tomorrow.formatNumeric(persianDigits = false)
        val afterTomorrow = today.plusDays(2)
        val afterTomorrowStr = afterTomorrow.formatNumeric(persianDigits = false)

        val prompt = """
            You are an expert Persian voice task parsing assistant for the Android app Taskyar.
            Today's Jalali date is $todayStr (${today.day} ${today.getMonthName()} ${today.year}).
            Tomorrow's Jalali date is $tomorrowStr.
            Day after tomorrow is $afterTomorrowStr.

            User spoken voice/text input: "$userInput"

            Extract:
            1. Clean concise task title (Persian, remove time/date words like 'فردا ساعت ۴', just the action or item)
            2. Due date in Jalali format YYYY/MM/DD (Latin digits 0-9). Accurately calculate relative dates (امروز, فردا, پس‌فردا, روزهای هفته).
            3. Due time in HH:mm 24-hour format (e.g. 09:00, 14:30, 16:00, 20:00). Understand 'صبح', 'عصر', 'بعدازظهر', 'شب'. Default to 10:00 if unspecified.
            4. Priority: exactly one of LOW, MEDIUM, HIGH, or URGENT.
            5. Alarm: true or false (true if has specific time or importance).
            6. Category: exactly one of "کاری", "شخصی", "تحصیلی", "خرید", "سلامت", or "عمومی".
            7. Brief 1-sentence reasoning in Persian.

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

        try {
            // Check for API key if provided via BuildConfig or environment
            val apiKey = try {
                val clazz = Class.forName("com.example.BuildConfig")
                val field = clazz.getField("GEMINI_API_KEY")
                field.get(null) as? String ?: ""
            } catch (e: Exception) {
                ""
            }

            if (apiKey.isNotBlank()) {
                val model = GenerativeModel(
                    modelName = MODEL_NAME,
                    apiKey = apiKey
                )
                val response = model.generateContent(prompt)
                val text = response.text ?: ""
                parseAiJson(text, userInput, todayStr)
            } else {
                fallbackParser(userInput, today, todayStr, tomorrowStr, afterTomorrowStr)
            }
        } catch (e: Exception) {
            fallbackParser(userInput, today, todayStr, tomorrowStr, afterTomorrowStr)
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
            val reasoning = Regex("\"reasoning\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: "تنظیم هوشمند با جمینای"

            return AiTaskSuggestion(title, date, time, priority, hasAlarm, category, reasoning)
        } catch (e: Exception) {
            val today = JalaliCalendar.now()
            return fallbackParser(originalInput, today, defaultDate, defaultDate, defaultDate)
        }
    }

    private fun fallbackParser(
        input: String,
        today: com.example.calendar.JalaliDate,
        todayStr: String,
        tomorrowStr: String,
        afterTomorrowStr: String
    ): AiTaskSuggestion {
        val lower = input.lowercase()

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
                extractedTime = String.format("%02d:%s", finalH.coerceIn(0, 23), minute)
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
        val removeWords = listOf("فردا", "پس فردا", "پس‌فردا", "امروز", "ساعت", "صبح", "عصر", "شب", "بعد از ظهر", "فوری", "مهم", "دارم", "باید", "لطفا", "حتما")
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
            reasoning = "تشخیص هوشمند مشخصات، زمان و اولویت از صوت شما"
        )
    }

    suspend fun generateDailyAdvice(tasks: List<TaskEntity>): String = withContext(Dispatchers.IO) {
        val completed = tasks.count { it.isCompleted }
        val pending = tasks.size - completed
        val highPriorityPending = tasks.count { !it.isCompleted && (it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT) }

        if (tasks.isEmpty()) {
            return@withContext "امروز هیچ وظیفه‌ای ثبت نشده است. روز خوبی برای برنامه‌ریزی اهداف جدید است!"
        }
        if (pending == 0) {
            return@withContext "فوق‌العاده است! شما تمام وظایف امروز را به اتمام رسانده‌اید. زمان استراحت است."
        }
        if (highPriorityPending > 0) {
            return@withContext "تمرکز اصلی امروز خود را روی $highPriorityPending وظیفه مهم و دارای اولویت بالا قرار دهید تا بازدهی بیشتری داشته باشید."
        }
        "شما $pending وظیفه باقی‌مانده دارید. با تکنیک پومودورو و اولویت‌بندی می‌توانید همه را امروز به پایان برسانید."
    }
}
