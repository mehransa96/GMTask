package com.example.ai

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskPriority
import java.util.Locale

/**
 * A task extracted from free text (typed or dictated).
 *
 * [suggestedTime] is `HH:mm`, or blank when the text names no time; callers map blank to a
 * task without a due time rather than inventing one.
 */
data class AiTaskSuggestion(
    val title: String,
    val suggestedDateJalali: String,
    val suggestedTime: String,
    val priority: TaskPriority,
    val hasAlarm: Boolean,
    val category: String,
    val reasoning: String
)

/**
 * On-device parser for Persian task sentences, used when no AI provider is configured or the
 * provider fails. Speech recognizers return Persian digits ("ساعت ۴") or number words
 * ("ساعت چهار"), and keyboards mix Arabic and Persian letters, so everything is matched on
 * [PersianText.normalizeForSearch] keys while the title keeps the user's original spelling.
 */
object LocalTaskParser {

    private val NUMBER_WORDS = mapOf(
        "یک" to 1, "یه" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
        "شش" to 6, "شیش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10,
        "یازده" to 11, "دوازده" to 12
    )

    private val MORNING = setOf("صبح")
    private val NOON = setOf("ظهر")
    private val EVENING = setOf("بعدازظهر", "بعد از ظهر", "عصر", "غروب")
    private val NIGHT = setOf("شب", "امشب")
    private val PERIODS = MORNING + NOON + EVENING + NIGHT

    private val URGENT = setOf("فوری", "خیلی مهم", "حیاتی", "ضروری", "اولویت فوری")
    private val HIGH = setOf("مهم", "اولویت بالا", "اولویت زیاد")
    private val LOW = setOf("اولویت پایین", "اولویت کم", "عادی", "فرصت هست")
    private val MEDIUM_PHRASES = setOf("اولویت متوسط")

    private val DATE_WORDS = setOf("امروز", "فردا", "پس فردا", "امشب")

    /** Words that only carry scheduling/command meaning and are dropped from the title. */
    private val FILLERS = setOf(
        "ساعت", "دارم", "باید", "لطفا", "لطفاً", "حتما", "حتماً",
        "ثبت کن", "یادآوری کن", "یاداوری کن", "تنظیم کن", "یادم بنداز", "اضافه کن"
    )

    private val CATEGORY_KEYWORDS = listOf(
        "خرید" to listOf("خرید", "سوپرمارکت", "نان", "میوه", "فروشگاه"),
        "سلامت" to listOf("دکتر", "پزشک", "آزمایش", "دارو", "ورزش", "سلامت", "قرص"),
        "تحصیلی" to listOf("درس", "دانشگاه", "مدرسه", "امتحان", "تحصیلی", "مقاله"),
        "کاری" to listOf("جلسه", "کاری", "شرکت", "مدیر", "همکار", "قرارداد", "اداری", "فایل"),
        "مالی" to listOf("قسط", "قبض", "بانک", "پرداخت", "حقوق"),
        "شخصی" to listOf("خانواده", "خانه", "شخصی", "تلفن", "تبریک")
    )

    private val CLOCK = Regex("^(\\d{1,2}):(\\d{2})$")
    private val WHITESPACE = Regex("\\s+")

    fun parse(input: String, today: JalaliDate, defaultDate: JalaliDate = today): AiTaskSuggestion {
        val tokens = input.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        val keys = tokens.map { PersianText.normalizeForSearch(it) }
        val consumed = BooleanArray(tokens.size)

        val date = parseDate(keys, consumed, today, defaultDate)
        val time = parseTime(keys, consumed)
        val priority = parsePriority(keys, consumed)
        markPhrases(keys, consumed, FILLERS)

        val normalized = PersianText.normalizeForSearch(input)
        val category = CATEGORY_KEYWORDS.firstOrNull { (_, words) -> words.any { normalized.contains(it) } }?.first
            ?: "عمومی"

        val title = tokens.filterIndexed { i, _ -> !consumed[i] }
            .joinToString(" ")
            .trim(' ', '،', ',', '.', '!', '؟', '?')
        val timeText = time?.let { String.format(Locale.ROOT, "%02d:%02d", it.first, it.second) }

        return AiTaskSuggestion(
            title = AiOutputSanitizer.title(title, input),
            suggestedDateJalali = date.formatNumeric(persianDigits = false),
            suggestedTime = timeText.orEmpty(),
            priority = priority,
            hasAlarm = timeText != null,
            category = category,
            reasoning = if (timeText != null) {
                "پردازش محلی روی دستگاه: تاریخ و ساعت از متن شما استخراج شد."
            } else {
                "پردازش محلی روی دستگاه: ساعتی در متن نبود؛ وظیفه بدون ساعت و یادآور ثبت می‌شود."
            }
        )
    }

    private fun parseDate(keys: List<String>, consumed: BooleanArray, today: JalaliDate, default: JalaliDate): JalaliDate {
        val found = markPhrases(keys, consumed, DATE_WORDS)
        return when {
            "پس فردا" in found -> today.plusDays(2)
            "فردا" in found -> today.plusDays(1)
            "امروز" in found || "امشب" in found -> today
            else -> default
        }
    }

    /** Returns (hour, minute) or null when the text names no time. */
    private fun parseTime(keys: List<String>, consumed: BooleanArray): Pair<Int, Int>? {
        val period = periodAt(keys)
        for (i in keys.indices) {
            CLOCK.matchEntire(keys[i])?.let { m ->
                val h = m.groupValues[1].toInt()
                val min = m.groupValues[2].toInt()
                if (h in 0..23 && min in 0..59) {
                    consumed[i] = true
                    if (i > 0 && keys[i - 1] == "ساعت") consumed[i - 1] = true
                    markPhrases(keys, consumed, PERIODS)
                    return applyPeriod(h, period?.first) to min
                }
            }
        }
        for (i in keys.indices) {
            val afterSaat = i > 0 && keys[i - 1] == "ساعت"
            val hour = numberOf(keys[i]) ?: continue
            val beforePeriod = keys.getOrNull(i + 1)?.let { next -> PERIODS.any { it == next || it.startsWith("$next ") } } == true
            if (!afterSaat && !beforePeriod) continue
            if (hour !in 0..24) continue
            consumed[i] = true
            if (afterSaat) consumed[i - 1] = true
            val minute = minuteAfter(keys, i, consumed)
            markPhrases(keys, consumed, PERIODS)
            return applyPeriod(hour, period?.first) % 24 to minute
        }
        // A time of day without a clock time, e.g. "فردا صبح".
        val (p, _) = period ?: return null
        markPhrases(keys, consumed, PERIODS - "امشب")
        return when (p) {
            in MORNING -> 9 to 0
            in NOON -> 12 to 0
            in EVENING -> 17 to 0
            else -> 20 to 0
        }
    }

    private fun periodAt(keys: List<String>): Pair<String, Int>? {
        for (i in keys.indices) {
            for (len in 3 downTo 1) {
                if (i + len > keys.size) continue
                val phrase = keys.subList(i, i + len).joinToString(" ")
                if (phrase in PERIODS) return phrase to i
            }
        }
        return null
    }

    private fun applyPeriod(hour: Int, period: String?): Int = when {
        period == null -> hour
        period in NIGHT && hour == 12 -> 0
        (period in EVENING || period in NIGHT) && hour in 1..11 -> hour + 12
        period in NOON && hour in 1..5 -> hour + 12
        else -> hour
    }

    /** Handles "و نیم", "نیم", "و ربع" right after the hour. */
    private fun minuteAfter(keys: List<String>, hourIndex: Int, consumed: BooleanArray): Int {
        var j = hourIndex + 1
        val hasAnd = keys.getOrNull(j) == "و"
        if (hasAnd) j++
        val minute = when (keys.getOrNull(j)) {
            "نیم" -> 30
            "ربع" -> 15
            else -> return 0
        }
        if (hasAnd) consumed[hourIndex + 1] = true
        consumed[j] = true
        return minute
    }

    private fun numberOf(key: String): Int? = key.toIntOrNull() ?: NUMBER_WORDS[key]

    private fun parsePriority(keys: List<String>, consumed: BooleanArray): TaskPriority {
        val found = markPhrases(keys, consumed, URGENT + HIGH + LOW + MEDIUM_PHRASES)
        return when {
            found.any { it in URGENT } -> TaskPriority.URGENT
            found.any { it in HIGH } -> TaskPriority.HIGH
            found.any { it in LOW } -> TaskPriority.LOW
            else -> TaskPriority.MEDIUM
        }
    }

    /**
     * Marks every occurrence of [phrases] (1–3 words, matched on whole tokens, longest first)
     * as consumed and returns the phrases found. A single token may itself contain a space
     * after normalization ("پس‌فردا" → "پس فردا").
     */
    private fun markPhrases(keys: List<String>, consumed: BooleanArray, phrases: Set<String>): Set<String> {
        val found = mutableSetOf<String>()
        var i = 0
        while (i < keys.size) {
            var matched = 0
            for (len in 3 downTo 1) {
                if (i + len > keys.size) continue
                val phrase = keys.subList(i, i + len).joinToString(" ")
                if (phrase in phrases) {
                    found += phrase
                    matched = len
                    break
                }
            }
            if (matched > 0) {
                for (k in i until i + matched) consumed[k] = true
                i += matched
            } else {
                i++
            }
        }
        return found
    }
}
