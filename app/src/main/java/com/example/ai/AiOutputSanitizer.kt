package com.example.ai

import com.example.calendar.JalaliDate
import com.example.data.TaskPriority
import com.example.worker.ReminderTime

/**
 * Model output is untrusted input. Everything a model proposes (dates, times, enums, titles)
 * is validated here before it can reach the database, so malformed or hallucinated values fall
 * back to safe defaults instead of producing unparseable rows.
 */
object AiOutputSanitizer {
    const val MAX_TITLE_LENGTH = 200

    val KNOWN_CATEGORIES = listOf("کاری", "شخصی", "تحصیلی", "خرید", "سلامت", "مالی", "عمومی")

    fun date(raw: String?, fallback: String): String =
        JalaliDate.parse(raw)?.formatNumeric(persianDigits = false) ?: fallback

    /** Returns `HH:mm` or null. */
    fun time(raw: String?): String? = ReminderTime.parseTime(raw)?.let {
        String.format(java.util.Locale.ROOT, "%02d:%02d", it.hour, it.minute)
    }

    fun priority(raw: String?, fallback: TaskPriority = TaskPriority.MEDIUM): TaskPriority =
        raw?.trim()?.uppercase()?.let { name -> TaskPriority.entries.firstOrNull { it.name == name } } ?: fallback

    fun title(raw: String?, fallback: String): String {
        val cleaned = raw?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        return cleaned.ifBlank { fallback.trim() }.take(MAX_TITLE_LENGTH)
    }

    fun category(raw: String?, fallback: String = "عمومی"): String {
        val cleaned = raw?.trim().orEmpty()
        return if (cleaned.isBlank() || cleaned.length > 40) fallback else cleaned
    }

    /** Strips Markdown code fences that models often wrap JSON in. */
    fun stripCodeFences(text: String): String =
        text.replace("```json", "").replace("```", "").trim()
}

/** Maps AI failures to short, localized, actionable messages (never raw stack traces). */
object AiErrors {
    fun userMessage(e: Throwable): String {
        val msg = e.message.orEmpty()
        return when {
            e is java.net.UnknownHostException || e is java.net.ConnectException ->
                "اتصال اینترنت برقرار نیست؛ کار به‌صورت محلی ثبت شد."
            e is java.net.SocketTimeoutException -> "پاسخ سرویس هوش مصنوعی طول کشید؛ دوباره تلاش کنید."
            msg.contains("(401)") || msg.contains("(403)") -> "کلید API نامعتبر است؛ آن را در تنظیمات هوش مصنوعی بررسی کنید."
            msg.contains("(429)") -> "سقف درخواست‌های سرویس هوش مصنوعی پر شده است؛ کمی بعد تلاش کنید."
            msg.contains("کلید API") -> msg
            else -> "سرویس هوش مصنوعی در دسترس نبود؛ از پردازش محلی استفاده شد."
        }
    }
}
