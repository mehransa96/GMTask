package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("پیرو سیستم"),
    LIGHT("روشن"),
    DARK("تاریک")
}

enum class AccentOption(val label: String, val primary: Color, val primaryDark: Color, val container: Color) {
    EMERALD(
        label = "فیروزه‌ای زمردی",
        primary = Color(0xFF0F766E),
        primaryDark = Color(0xFF2DD4BF),
        container = Color(0xFFCCFBF1)
    ),
    BLUE(
        label = "آبی کاربنی",
        primary = Color(0xFF1D4ED8),
        primaryDark = Color(0xFF60A5FA),
        container = Color(0xFFDBEAFE)
    ),
    VIOLET(
        label = "ارغوانی مدرن",
        primary = Color(0xFF6D28D9),
        primaryDark = Color(0xFFA78BFA),
        container = Color(0xFFEDE9FE)
    ),
    AMBER(
        label = "کهربایی گرم",
        primary = Color(0xFFB45309),
        primaryDark = Color(0xFFFBBF24),
        container = Color(0xFFFEF3C7)
    ),
    ROSE(
        label = "گل‌بهی مرجانی",
        primary = Color(0xFFBE123C),
        primaryDark = Color(0xFFFB7185),
        container = Color(0xFFFFE4E6)
    )
}

enum class FontScaleOption(val label: String, val scaleFactor: Float) {
    COMPACT("فشرده (کوچک)", 0.88f),
    STANDARD("استاندارد (متوسط)", 1.0f),
    LARGE("خوانا (بزرگ)", 1.15f)
}
