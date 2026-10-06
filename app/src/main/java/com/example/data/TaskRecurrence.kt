package com.example.data

enum class TaskRecurrence(val titleFa: String) {
    NONE("بدون تکرار"),
    DAILY("روزانه"),
    WEEKLY("هفتگی"),
    MONTHLY("ماهانه");

    fun getSummary(
        interval: Int = 1,
        daysOfWeek: String? = null,
        endDateJalali: String? = null
    ): String {
        if (this == NONE) return "بدون تکرار"

        val baseText = when (this) {
            DAILY -> if (interval <= 1) "روزانه" else "هر $interval روز"
            WEEKLY -> {
                val intervalPrefix = if (interval <= 1) "هفتگی" else "هر $interval هفته"
                if (!daysOfWeek.isNullOrBlank()) {
                    val dayNames = daysOfWeek.split(",")
                        .mapNotNull { it.trim().toIntOrNull() }
                        .mapNotNull { getPersianDayName(it) }
                    if (dayNames.isNotEmpty()) {
                        "$intervalPrefix (${dayNames.joinToString("، ")})"
                    } else intervalPrefix
                } else {
                    intervalPrefix
                }
            }
            MONTHLY -> if (interval <= 1) "ماهانه" else "هر $interval ماه"
            NONE -> "بدون تکرار"
        }

        return if (!endDateJalali.isNullOrBlank()) {
            "$baseText (تا $endDateJalali)"
        } else {
            baseText
        }
    }

    companion object {
        fun getPersianDayName(dayIndex: Int): String? {
            return when (dayIndex) {
                0 -> "شنبه"
                1 -> "یکشنبه"
                2 -> "دوشنبه"
                3 -> "سه‌شنبه"
                4 -> "چهارشنبه"
                5 -> "پنجشنبه"
                6 -> "جمعه"
                else -> null
            }
        }
    }
}
