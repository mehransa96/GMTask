package com.example.ai

import com.example.BuildConfig
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiAiAssistant {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun analyzeScheduleAndSuggest(tasks: List<TaskEntity>): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Throwable) {
            ""
        }

        // If no API key or offline, use smart local rule-based intelligence
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext generateLocalSmartAdvice(tasks)
        }

        try {
            val taskListSummary = tasks.filter { !it.isCompleted }.joinToString("\n") {
                "- ${it.title} (اولویت: ${it.priority.label}، دسته‌بندی: ${it.category}، تاریخ: ${it.dueDateJalali} ${it.dueTime})"
            }

            val prompt = """
                شما یک مشاور و دستیار هوشمند مدیریت زمان و برنامه‌ریزی شخصی برای فارسی‌زبانان هستید.
                لیست کارهای باقی‌مانده کاربر به شرح زیر است:
                $taskListSummary

                لطفاً یک تحلیل کوتاه، بسیار کاربردی، هوشمند و انگیزشی به زبان فارسی شامل موارد زیر ارائه دهید:
                ۱. چیدمان بهینه اولویت‌ها (تکنیک ماتریس آیزنهاور یا قورباغه را قورت بده)
                ۲. پیشنهاد زمان‌بندی مناسب برای کارهای امروز
                ۳. یک نکته طلایی برای افزایش تمرکز و جلوگیری از اهمال‌کاری
                پاسخ را بسیار تمیز، با فرمت بالت پوینت و به دور از پرگویی بنویسید.
            """.trimIndent()

            val jsonBody = JSONObject().apply {
                val contents = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val parts = JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        }
                        put("parts", parts)
                    }
                    put(contentObj)
                }
                put("contents", contents)
            }

            val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaType())
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext generateLocalSmartAdvice(tasks)
            }

            val responseStr = response.body?.string().orEmpty()
            val resJson = JSONObject(responseStr)
            val candidates = resJson.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val content = firstCandidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text")

            if (!text.isNullOrBlank()) {
                text.trim()
            } else {
                generateLocalSmartAdvice(tasks)
            }
        } catch (e: Exception) {
            generateLocalSmartAdvice(tasks)
        }
    }

    suspend fun breakdownTask(taskTitle: String): List<String> = withContext(Dispatchers.IO) {
        val apiKey = try { BuildConfig.GEMINI_API_KEY } catch (e: Throwable) { "" }

        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext listOf(
                "مرحله ۱: بررسی پیش‌نیازها و تعیین هدف جزئی",
                "مرحله ۲: آماده‌سازی ابزارها و محیط کار بدون حواس‌پرتی",
                "مرحله ۳: اجرای بخش اصلی با تکنیک پومودورو (۲۵ دقیقه)",
                "مرحله ۴: بازبینی نهایی و علامت‌گذاری به عنوان انجام شده"
            )
        }

        try {
            val prompt = "این وظیفه را به ۳ الی ۵ گام کوچک و اجرایی به فارسی تقسیم کن: \"$taskTitle\". فقط هر گام را در یک خط با علامت - بنویس."
            val jsonBody = JSONObject().apply {
                val contents = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val parts = JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        }
                        put("parts", parts)
                    }
                    put(contentObj)
                }
                put("contents", contents)
            }

            val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaType())
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"
            val request = Request.Builder().url(url).post(requestBody).build()
            val response = client.newCall(request).execute()
            val responseStr = response.body?.string().orEmpty()
            val resJson = JSONObject(responseStr)
            val text = resJson.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: ""

            val lines = text.lines()
                .map { it.trim().removePrefix("-").removePrefix("*").trim() }
                .filter { it.isNotBlank() }

            if (lines.isNotEmpty()) lines else listOf("گام اول: شروع با تمرکز", "گام دوم: اتمام و بازبینی")
        } catch (e: Exception) {
            listOf("گام ۱: شروع گام اول", "گام ۲: پیگیری و تکمیل")
        }
    }

    private fun generateLocalSmartAdvice(tasks: List<TaskEntity>): String {
        val pending = tasks.filter { !it.isCompleted }
        val urgent = pending.filter { it.priority == TaskPriority.URGENT }
        val high = pending.filter { it.priority == TaskPriority.HIGH }

        return buildString {
            appendLine("💡 **تحلیل هوشمند مدیریت زمان تسک‌یار**")
            appendLine()
            if (urgent.isNotEmpty()) {
                appendLine("🔴 **اولویت فوری:** شما ${JalaliCalendar.toPersianDigits(urgent.size.toString())} کار فوری دارید. قبل از هر کار دیگری این موارد را انجام دهید: «${urgent.first().title}».")
            } else if (high.isNotEmpty()) {
                appendLine("🟠 **تمرکز اصلی:** مهم‌ترین تسک شما برای ساعات اوج انرژی «${high.first().title}» است.")
            } else if (pending.isNotEmpty()) {
                appendLine("🟢 **جریان کار روان:** تمام کارهای شما اولویت متعادل دارند. توصیه می‌شود سخت‌ترین کار را در اولین فرصت انجام دهید.")
            } else {
                appendLine("✨ **تبریک!** در حال حاضر هیچ کار معوقه‌ای ندارید. زمان مناسبی برای استراحت یا برنامه‌ریزی اهداف جدید است.")
            }
            appendLine()
            appendLine("⏱ **تکنیک پیشنهادی:** استفاده از بازه‌های زمانی ۲۵ دقیقه‌ای (پومودورو) با ۵ دقیقه استراحت، بهره‌وری شما را تا ۴۰٪ افزایش می‌دهد.")
            appendLine("🛡️ در این حالت هوش مصنوعی تسک‌یار به صورت آفلاین و امن برنامه‌ریزی شما را مدیریت می‌کند.")
        }
    }
}
