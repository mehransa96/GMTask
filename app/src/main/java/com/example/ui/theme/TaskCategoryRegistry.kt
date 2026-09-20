package com.example.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Definition of a Task Category with an associated color and vector icon.
 */
data class TaskCategoryConfig(
    val name: String,
    val color: Color,
    val icon: ImageVector,
    val description: String = ""
)

object TaskCategoryRegistry {
    // Standard built-in categories
    val DEFAULT_CATEGORIES: List<TaskCategoryConfig> = listOf(
        TaskCategoryConfig(
            name = "کاری",
            color = Color(0xFF3B82F6), // Blue
            icon = Icons.Default.Work,
            description = "وظایف اداری، شرکتی و کاری"
        ),
        TaskCategoryConfig(
            name = "شخصی",
            color = Color(0xFF8B5CF6), // Purple
            icon = Icons.Default.Person,
            description = "اهداف و برنامه‌های فردی و خانوادگی"
        ),
        TaskCategoryConfig(
            name = "تحصیلی",
            color = Color(0xFFF59E0B), // Amber
            icon = Icons.Default.School,
            description = "مطالعه، دانشگاه، کلاس و آموزش"
        ),
        TaskCategoryConfig(
            name = "خرید",
            color = Color(0xFFEC4899), // Pink
            icon = Icons.Default.ShoppingCart,
            description = "لیست خرید روزمره، اقلام و هدایا"
        ),
        TaskCategoryConfig(
            name = "سلامت",
            color = Color(0xFF10B981), // Emerald
            icon = Icons.Default.Favorite,
            description = "ورزش، تغذیه، دارو و مراقبت بدنی"
        ),
        TaskCategoryConfig(
            name = "عمومی",
            color = Color(0xFF64748B), // Slate Grey
            icon = Icons.Default.Bookmark,
            description = "سایر یادداشت‌ها و کارهای متفرقه"
        ),
        TaskCategoryConfig(
            name = "مالی",
            color = Color(0xFF14B8A6), // Teal
            icon = Icons.Default.AccountBalanceWallet,
            description = "حسابداری، قبوض و پرداخت‌ها"
        ),
        TaskCategoryConfig(
            name = "ورزش",
            color = Color(0xFFF97316), // Orange
            icon = Icons.Default.FitnessCenter,
            description = "تمرینات ورزشی و پیاده‌روی"
        )
    )

    /**
     * Resolves the visual configuration (color & icon) for any category string.
     * If the category is customized or unknown, generates a deterministic pleasant color and icon.
     */
    fun getConfigForCategory(categoryName: String?): TaskCategoryConfig {
        val trimmed = categoryName?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "همه") {
            return TaskCategoryConfig("همه", Color(0xFF6366F1), Icons.Default.AllInclusive)
        }

        val match = DEFAULT_CATEGORIES.find { it.name.equals(trimmed, ignoreCase = true) }
        if (match != null) return match

        // Deterministic fallback for custom categories
        val fallbackColors = listOf(
            Color(0xFF3B82F6),
            Color(0xFF8B5CF6),
            Color(0xFFF59E0B),
            Color(0xFFEC4899),
            Color(0xFF10B981),
            Color(0xFF14B8A6),
            Color(0xFFF97316),
            Color(0xFF06B6D4),
            Color(0xFF6366F1)
        )
        val hash = kotlin.math.abs(trimmed.hashCode())
        val color = fallbackColors[hash % fallbackColors.size]
        val icon = when (hash % 4) {
            0 -> Icons.Default.EventNote
            1 -> Icons.Default.Lightbulb
            2 -> Icons.Default.Star
            else -> Icons.Default.Bookmark
        }

        return TaskCategoryConfig(trimmed, color, icon)
    }

    /**
     * Returns color associated with category name.
     */
    fun getCategoryColor(categoryName: String?): Color {
        return getConfigForCategory(categoryName).color
    }

    /**
     * Returns icon associated with category name.
     */
    fun getCategoryIcon(categoryName: String?): ImageVector {
        return getConfigForCategory(categoryName).icon
    }
}
