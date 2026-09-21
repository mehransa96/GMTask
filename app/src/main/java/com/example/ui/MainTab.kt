package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class MainTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TASKS("وظایف", Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle),
    CALENDAR("تقویم", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    NOTES("یادداشت‌ها", Icons.Filled.EditNote, Icons.Outlined.EditNote),
    AI_PLANNER("هوش مصنوعی", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    WEEKLY_REPORT("گزارش", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    SETTINGS("تنظیمات", Icons.Filled.Settings, Icons.Outlined.Settings)
}
