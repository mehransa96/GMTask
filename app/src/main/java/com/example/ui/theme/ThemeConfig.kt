package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("پیرو سیستم"),
    LIGHT("روشن"),
    DARK("تاریک")
}

enum class AccentOption(val label: String, val primary: Color, val primaryDark: Color, val container: Color) {
    EMERALD(
        label = "فیروزه‌ای زمردی (نئون)",
        primary = Color(0xFF0D9488),
        primaryDark = Color(0xFF2DD4BF),
        container = Color(0xFFCCFBF1)
    ),
    BLUE(
        label = "آبی کاربنی (کبالت)",
        primary = Color(0xFF2563EB),
        primaryDark = Color(0xFF38BDF8),
        container = Color(0xFFDBEAFE)
    ),
    VIOLET(
        label = "ارغوانی مدرن (زنبقی)",
        primary = Color(0xFF7C3AED),
        primaryDark = Color(0xFFA78BFA),
        container = Color(0xFFEDE9FE)
    ),
    AMBER(
        label = "کهربایی آفتابی (طلایی)",
        primary = Color(0xFFD97706),
        primaryDark = Color(0xFFFBBF24),
        container = Color(0xFFFEF3C7)
    ),
    ROSE(
        label = "مرجانی درخشان (رز)",
        primary = Color(0xFFE11D48),
        primaryDark = Color(0xFFFB7185),
        container = Color(0xFFFFE4E6)
    )
}

enum class FontScaleOption(val label: String, val scaleFactor: Float) {
    COMPACT("فشرده (کوچک)", 0.88f),
    STANDARD("استاندارد (متوسط)", 1.0f),
    LARGE("خوانا (بزرگ)", 1.15f)
}
