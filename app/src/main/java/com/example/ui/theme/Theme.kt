package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun TaskYarTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentOption: AccentOption = AccentOption.EMERALD,
    fontScale: FontScaleOption = FontScaleOption.STANDARD,
    content: @Composable () -> Unit
) {
    DynamicMaterialThemeWrapper(
        themeMode = themeMode,
        accentOption = accentOption,
        fontScale = fontScale,
        content = content
    )
}
