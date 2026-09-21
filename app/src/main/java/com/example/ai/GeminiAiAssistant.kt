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
    // Uses standard Google Gemini flash model
    private const val MODEL_NAME = "gemini-2.5-flash"

    suspend fun analyzeTaskInput(userInput: String): AiTaskSuggestion = withContext(Dispatchers.IO) {
        val today = JalaliCalendar.now()
        val todayStr = today.formatNumeric(persianDigits = false)
        val tomorrow = today.plusDays(1)
        val tomorrowStr = tomorrow.formatNumeric(persianDigits = false)

        val prompt = """
            You are a smart Persian task planner assistant.
            Today's Jalali date is $todayStr (${today.day} ${today.getMonthName()} ${today.year}).
            Tomorrow's Jalali date is $tomorrowStr.

            User raw task input: "$userInput"

            Extract:
            1. Clean concise task title (Persian)
            2. Due date in Jalali format YYYY/MM/DD (Latin digits 0-9). If not specified, choose $todayStr or $tomorrowStr if context implies tomorrow.
            3. Due time in HH:mm (e.g. 09:00, 14:30, 20:00). Default to 10:00 if unspecified.
            4. Priority: LOW, MEDIUM, HIGH, or URGENT.
            5. Alarm: true or false (true if has specific time or importance).
            6. Category: "کاری", "شخصی", "تحصیلی", "خرید", "سلامت", or "عمومی".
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
                fallbackParser(userInput, todayStr, tomorrowStr)
            }
        } catch (e: Exception) {
            fallbackParser(userInput, todayStr, tomorrowStr)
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
            val reasoning = Regex("\"reasoning\"\\s*:\\s*\"([^\"]+)\"").find(clean)?.groupValues?.get(1) ?: "تنظیم شده بر اساس تحلیل متن شما"

            return AiTaskSuggestion(title, date, time, priority, hasAlarm, category, reasoning)
        } catch (e: Exception) {
            return fallbackParser(originalInput, defaultDate, defaultDate)
        }
    }

    private fun fallbackParser(input: String, todayStr: String, tomorrowStr: String): AiTaskSuggestion {
        val isTomorrow = input.contains("فردا")
        val isUrgent = input.contains("فوری") || input.contains("حیاتی") || input.contains("مهم")
        val isPersonal = input.contains("خرید") || input.contains("خانه") || input.contains("ورزش")

        val date = if (isTomorrow) tomorrowStr else todayStr
        val priority = if (isUrgent) TaskPriority.URGENT else TaskPriority.HIGH
        val category = if (isPersonal) "شخصی" else "کاری"

        return AiTaskSuggestion(
            title = input.replace("فردا", "").replace("فوری", "").trim().ifEmpty { input },
            suggestedDateJalali = date,
            suggestedTime = "10:00",
            priority = priority,
            hasAlarm = true,
            category = category,
            reasoning = "بر اساس کلمات کلیدی هوشمندانه تنظیم گردید."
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
