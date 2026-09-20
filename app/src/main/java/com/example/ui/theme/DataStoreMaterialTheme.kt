package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.ui.settings.PreferencesManager
import com.example.ui.settings.UserPreferences

/**
 * Custom MaterialTheme wrapper that uses the Jetpack DataStore [PreferencesManager]
 * to automatically observe and dynamically switch between Light, Dark, and System modes,
 * along with dynamic Accent palettes and typography scaling based on user preferences.
 */
@Composable
fun DataStoreMaterialTheme(
    preferencesManager: PreferencesManager? = null,
    fallbackThemeMode: ThemeMode = ThemeMode.SYSTEM,
    fallbackAccentOption: AccentOption = AccentOption.EMERALD,
    fallbackFontScale: FontScaleOption = FontScaleOption.STANDARD,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val manager = remember(context, preferencesManager) {
        preferencesManager ?: PreferencesManager(context)
    }

    val userPreferences by manager.userPreferencesFlow.collectAsState(
        initial = UserPreferences(
            themeMode = fallbackThemeMode,
            accentOption = fallbackAccentOption,
            fontScale = fallbackFontScale
        )
    )

    DynamicMaterialThemeWrapper(
        themeMode = userPreferences.themeMode,
        accentOption = userPreferences.accentOption,
        fontScale = userPreferences.fontScale,
        content = content
    )
}

/**
 * Core dynamic theme resolver that applies the appropriate M3 color scheme and typography
 * based on the resolved dark mode state.
 */
@Composable
fun DynamicMaterialThemeWrapper(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentOption: AccentOption = AccentOption.EMERALD,
    fontScale: FontScaleOption = FontScaleOption.STANDARD,
    content: @Composable () -> Unit
) {
    val systemInDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemInDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accentOption.primaryDark,
            onPrimary = Color(0xFF032221),
            primaryContainer = accentOption.primaryDark.copy(alpha = 0.18f),
            onPrimaryContainer = accentOption.primaryDark,
            secondary = accentOption.primaryDark.copy(alpha = 0.90f),
            onSecondary = Color(0xFF0B111E),
            secondaryContainer = Color(0xFF1E293B),
            onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = Color(0xFF38BDF8),
            onTertiary = Color(0xFF082F49),
            tertiaryContainer = Color(0xFF0C4A6E),
            onTertiaryContainer = Color(0xFFBAE6FD),
            background = Color(0xFF080C14),
            onBackground = Color(0xFFF8FAFC),
            surface = Color(0xFF0F172A),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF1E293B),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF334155),
            outlineVariant = Color(0xFF1E293B),
            error = Color(0xFFF87171),
            onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFECACA)
        )
    } else {
        lightColorScheme(
            primary = accentOption.primary,
            onPrimary = Color.White,
            primaryContainer = accentOption.container,
            onPrimaryContainer = accentOption.primary,
            secondary = accentOption.primary.copy(alpha = 0.85f),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF1F5F9),
            onSecondaryContainer = Color(0xFF334155),
            tertiary = Color(0xFF0284C7),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE0F2FE),
            onTertiaryContainer = Color(0xFF0369A1),
            background = Color(0xFFF8FAFC),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFF1F5F9),
            onSurfaceVariant = Color(0xFF64748B),
            outline = Color(0xFFE2E8F0),
            outlineVariant = Color(0xFFCBD5E1),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF991B1B)
        )
    }

    val typography = getScaledTypography(fontScale.scaleFactor)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content
    )
}
