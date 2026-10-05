package com.example.ai

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity

/** A suggested first message: what the chip shows and what is sent to the assistant. */
data class ChatStarter(val label: String, val prompt: String)

/**
 * Starter chips built from the user's tasks ("۳ کار عقب‌افتاده را مرور کن") instead of a fixed
 * list. Each prompt uses wording the on-device secretary answers (see [LocalSecretary]).
 */
object ChatStarters {

    private const val PLAN_TODAY = "🚀 برنامه‌ریزی دقیق ساعت‌به‌ساعت امروز"
    private const val PRIORITIES = "🎯 تحلیل ماتریس آیزنهاور (فوری و مهم)"
    private const val OVERDUE = "⚠️ بررسی وظایف معوقه و مدیریت ریسک"
    private const val TOMORROW = "📅 قرارهای فردا و تقویم پیش‌رو"
    private const val REPORT = "📊 گزارش پیشرفت و تحلیل وضعیت"

    val DEFAULT = listOf(
        ChatStarter("برنامه ساعت‌به‌ساعت امروزم را بچین", PLAN_TODAY),
        ChatStarter("کدام کارها فوری و مهم‌ترند؟", PRIORITIES),
        ChatStarter("وظایف عقب‌افتاده‌ام را مرور کن", OVERDUE),
        ChatStarter("فردا چه کارهایی دارم؟", TOMORROW)
    )

    fun build(tasks: List<TaskEntity>, today: JalaliDate, max: Int = 4): List<ChatStarter> {
        val todayKey = today.formatNumeric(false)
        val tomorrowKey = today.plusDays(1).formatNumeric(false)
        val open = tasks.filter { !it.isCompleted }
        val overdue = open.count { it.dueDateJalali < todayKey }
        val todayOpen = open.count { it.dueDateJalali == todayKey }
        val tomorrow = open.count { it.dueDateJalali == tomorrowKey }
        fun fa(s: String) = PersianText.toPersianDigits(s)

        val out = mutableListOf<ChatStarter>()
        if (overdue > 0) out += ChatStarter(fa("$overdue کار عقب‌افتاده را مرور کن"), OVERDUE)
        if (todayOpen > 0) out += ChatStarter(fa("برنامه $todayOpen کار امروز را ساعت‌به‌ساعت بچین"), PLAN_TODAY)
        if (todayOpen + overdue >= 2) out += ChatStarter("از کدام کار شروع کنم؟", PRIORITIES)
        out += if (tomorrow > 0) ChatStarter(fa("فردا $tomorrow کار داری؛ مرورش کن"), TOMORROW) else ChatStarter("فردا چه کارهایی دارم؟", TOMORROW)
        if (tasks.any { it.isCompleted }) out += ChatStarter("گزارش پیشرفتم را بده", REPORT)
        // A new install has nothing to tailor to.
        val result = if (out.size < 2) DEFAULT else out
        return result.distinctBy { it.prompt }.take(max)
    }
}

/** The conversation as plain text for sharing (oldest first, without Markdown). */
fun conversationText(messages: List<AssistantChatMessage>): String =
    messages.filter { it.content.isNotBlank() }.joinToString("\n\n") { m ->
        val who = if (m.role == ChatRole.USER) "👤 من" else "✨ دستیار"
        "$who:\n" + com.example.util.ChatMarkdown.toPlainText(m.content).trim()
    }
