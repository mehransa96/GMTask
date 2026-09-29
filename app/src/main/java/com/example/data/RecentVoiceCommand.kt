package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class RecentVoiceCommand(
    val id: String = UUID.randomUUID().toString(),
    val commandText: String,
    val timestamp: Long = System.currentTimeMillis(),
    val categoryHint: String = "کاری",
    val executionCount: Int = 1
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("commandText", commandText)
            put("timestamp", timestamp)
            put("categoryHint", categoryHint)
            put("executionCount", executionCount)
        }
    }

    fun getRelativeTimeDescription(): String {
        val diff = System.currentTimeMillis() - timestamp
        return when {
            diff < 60_000L -> "هم‌اکنون"
            diff < 3600_000L -> "${diff / 60_000L} دقیقه پیش"
            diff < 86400_000L -> "${diff / 3600_000L} ساعت پیش"
            diff < 172800_000L -> "دیروز"
            else -> {
                val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
                sdf.format(Date(timestamp))
            }
        }
    }

    companion object {
        fun fromJson(json: JSONObject): RecentVoiceCommand {
            return RecentVoiceCommand(
                id = json.optString("id", UUID.randomUUID().toString()),
                commandText = json.optString("commandText", ""),
                timestamp = json.optLong("timestamp", System.currentTimeMillis()),
                categoryHint = json.optString("categoryHint", "کاری"),
                executionCount = json.optInt("executionCount", 1)
            )
        }

        fun listToJsonString(list: List<RecentVoiceCommand>): String {
            val array = JSONArray()
            list.forEach { array.put(it.toJson()) }
            return array.toString()
        }

        fun listFromJsonString(jsonString: String): List<RecentVoiceCommand> {
            if (jsonString.isBlank()) return emptyList()
            return try {
                val array = JSONArray(jsonString)
                val list = mutableListOf<RecentVoiceCommand>()
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val cmd = fromJson(obj)
                    if (cmd.commandText.isNotBlank()) {
                        list.add(cmd)
                    }
                }
                list
            } catch (e: Exception) {
                emptyList()
            }
        }

        fun getDefaultInitialCommands(): List<RecentVoiceCommand> {
            val now = System.currentTimeMillis()
            return listOf(
                RecentVoiceCommand(
                    id = "default_1",
                    commandText = "جلسه کاری فردا ساعت ۴ بعد از ظهر با مدیر",
                    timestamp = now - 25 * 60 * 1000L,
                    categoryHint = "کاری",
                    executionCount = 3
                ),
                RecentVoiceCommand(
                    id = "default_2",
                    commandText = "یادآوری خرید دارو فردا ساعت ۹ صبح با آلارم",
                    timestamp = now - 120 * 60 * 1000L,
                    categoryHint = "سلامت",
                    executionCount = 2
                ),
                RecentVoiceCommand(
                    id = "default_3",
                    commandText = "ارسال گزارش مالی ماهانه تا پنجشنبه ساعت ۱۲ ظهر",
                    timestamp = now - 24 * 3600 * 1000L,
                    categoryHint = "مالی",
                    executionCount = 1
                ),
                RecentVoiceCommand(
                    id = "default_4",
                    commandText = "تماس با مشتری روز دوشنبه ساعت ۱۰:۳۰",
                    timestamp = now - 48 * 3600 * 1000L,
                    categoryHint = "تماس",
                    executionCount = 1
                ),
                RecentVoiceCommand(
                    id = "default_5",
                    commandText = "بررسی کارهای هفتگی فردا ساعت ۸ صبح",
                    timestamp = now - 72 * 3600 * 1000L,
                    categoryHint = "برنامه‌ریزی",
                    executionCount = 2
                )
            )
        }
    }
}

/** Pure list logic for recent voice/text commands, kept free of storage for unit testing. */
object RecentVoiceCommands {
    const val MAX_ENTRIES = 25

    /**
     * Decodes the stored JSON. `null` means "never stored" and yields the starter examples;
     * an explicitly stored empty list stays empty. (Previously "clear" wrote `[]`, which was
     * read back as empty and replaced by the examples again, so clearing never worked.)
     */
    fun decode(json: String?): List<RecentVoiceCommand> =
        if (json == null) RecentVoiceCommand.getDefaultInitialCommands()
        else RecentVoiceCommand.listFromJsonString(json)

    /** Moves an existing command (case-insensitive match) to the top, or adds a new one. */
    fun recordUsage(
        current: List<RecentVoiceCommand>,
        text: String,
        categoryHint: String?,
        nowMillis: Long
    ): List<RecentVoiceCommand> {
        val clean = text.trim()
        if (clean.isEmpty()) return current
        val existing = current.firstOrNull { it.commandText.trim().equals(clean, ignoreCase = true) }
        val updated = existing?.copy(
            timestamp = nowMillis,
            executionCount = existing.executionCount + 1,
            categoryHint = categoryHint ?: existing.categoryHint
        ) ?: RecentVoiceCommand(
            commandText = clean,
            timestamp = nowMillis,
            categoryHint = categoryHint ?: guessCategory(clean),
            executionCount = 1
        )
        return (listOf(updated) + current.filterNot { it === existing }).take(MAX_ENTRIES)
    }

    fun guessCategory(text: String): String {
        fun has(vararg words: String) = words.any { text.contains(it) }
        return when {
            has("جلسه", "کاری", "پروژه", "مدیر", "تیم") -> "کاری"
            has("دارو", "دکتر", "بیمارستان", "ورزش", "سلامت") -> "سلامت"
            has("مالی", "بانک", "قسط", "چک", "حساب") -> "مالی"
            has("خرید", "سوپرمارکت", "فروشگاه") -> "خرید"
            has("درس", "امتحان", "مطالعه", "کتاب") -> "آموزش"
            has("تماس", "زنگ", "پیام") -> "تماس"
            else -> "عمومی"
        }
    }
}
