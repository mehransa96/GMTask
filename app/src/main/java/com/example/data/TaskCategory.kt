package com.example.data

import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class TaskCategoryInfo(
    val id: String,
    val titleFa: String,
    val color: Color,
    val colorHex: String,
    val icon: ImageVector
)

object TaskCategories {
    val WORK = TaskCategoryInfo(
        id = "کاری",
        titleFa = "کاری",
        color = Color(0xFF3B82F6),
        colorHex = "#3B82F6",
        icon = Icons.Default.WorkOutline
    )
    val PERSONAL = TaskCategoryInfo(
        id = "شخصی",
        titleFa = "شخصی",
        color = Color(0xFF8B5CF6),
        colorHex = "#8B5CF6",
        icon = Icons.Default.PersonOutline
    )
    val STUDY = TaskCategoryInfo(
        id = "تحصیلی",
        titleFa = "تحصیلی",
        color = Color(0xFFF59E0B),
        colorHex = "#F59E0B",
        icon = Icons.Default.School
    )
    val SHOPPING = TaskCategoryInfo(
        id = "خرید",
        titleFa = "خرید",
        color = Color(0xFFEC4899),
        colorHex = "#EC4899",
        icon = Icons.Default.ShoppingCart
    )
    val HEALTH = TaskCategoryInfo(
        id = "سلامت",
        titleFa = "سلامت",
        color = Color(0xFF10B981),
        colorHex = "#10B981",
        icon = Icons.Default.FavoriteBorder
    )
    val FINANCE = TaskCategoryInfo(
        id = "مالی",
        titleFa = "مالی",
        color = Color(0xFF0D9488),
        colorHex = "#0D9488",
        icon = Icons.Default.AccountBalanceWallet
    )
    val GENERAL = TaskCategoryInfo(
        id = "عمومی",
        titleFa = "عمومی",
        color = Color(0xFF64748B),
        colorHex = "#64748B",
        icon = Icons.AutoMirrored.Filled.Label
    )

    val ALL_CATEGORIES: List<TaskCategoryInfo> = listOf(
        WORK,
        PERSONAL,
        STUDY,
        SHOPPING,
        HEALTH,
        FINANCE,
        GENERAL
    )

    fun getCategoryInfo(categoryName: String?): TaskCategoryInfo {
        if (categoryName.isNullOrBlank()) return GENERAL
        val trimmed = categoryName.trim()
        return ALL_CATEGORIES.firstOrNull { it.titleFa.equals(trimmed, ignoreCase = true) }
            ?: TaskCategoryInfo(
                id = trimmed,
                titleFa = trimmed,
                color = Color(0xFF64748B),
                colorHex = "#64748B",
                icon = Icons.Default.Bookmark
            )
    }

    fun getColor(categoryName: String?, customColorHex: String? = null): Color {
        parseHexColor(customColorHex)?.let { return Color(it) }
        return getCategoryInfo(categoryName).color
    }

    /**
     * `#RRGGBB` or `#AARRGGBB` (the leading # optional) as ARGB, or null. Same formats as
     * android.graphics.Color.parseColor accepted here, without the Android dependency, so the
     * desktop app shares this code.
     */
    fun parseHexColor(hex: String?): Long? {
        val digits = hex?.trim()?.removePrefix("#") ?: return null
        if (digits.length != 6 && digits.length != 8) return null
        val value = digits.toLongOrNull(16) ?: return null
        return if (digits.length == 6) value or 0xFF000000L else value
    }

    fun getColorHex(categoryName: String?): String {
        return getCategoryInfo(categoryName).colorHex
    }

    fun getIcon(categoryName: String?): ImageVector {
        return getCategoryInfo(categoryName).icon
    }
}
