package com.example.desktop.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkStatusColors
import com.example.ui.theme.LightStatusColors
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePalettes
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.toColorScheme

/** Vazirmatn (bundled) for Persian and Latin text, as in the Android app. */
val Vazirmatn = FontFamily(
    Font("font/vazirmatn.ttf", FontWeight.Normal),
    Font("font/vazirmatn.ttf", FontWeight.Medium),
    Font("font/vazirmatn.ttf", FontWeight.SemiBold),
    Font("font/vazirmatn.ttf", FontWeight.Bold)
)

/**
 * Desktop type scale: slightly denser than the phone (mouse + keyboard, larger viewing
 * distance is compensated by the bigger window), 14sp body for comfortable reading.
 */
private fun desktopTypography(): Typography {
    fun style(size: Int, weight: FontWeight, line: Int) = TextStyle(fontFamily = Vazirmatn, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)
    return Typography(
        displaySmall = style(30, FontWeight.Bold, 38),
        headlineMedium = style(24, FontWeight.Bold, 32),
        headlineSmall = style(20, FontWeight.Bold, 28),
        titleLarge = style(18, FontWeight.Bold, 26),
        titleMedium = style(15, FontWeight.SemiBold, 22),
        titleSmall = style(14, FontWeight.SemiBold, 20),
        bodyLarge = style(15, FontWeight.Normal, 24),
        bodyMedium = style(14, FontWeight.Normal, 22),
        bodySmall = style(12, FontWeight.Normal, 18),
        labelLarge = style(14, FontWeight.Medium, 20),
        labelMedium = style(12, FontWeight.Medium, 16),
        labelSmall = style(11, FontWeight.Medium, 16)
    )
}

private val DesktopShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/** The same presets as the Android app (ThemePalettes), right-to-left. */
@Composable
fun DesktopTheme(preset: ThemePreset, mode: ThemeMode, pureBlack: Boolean, content: @Composable () -> Unit) {
    val dark = mode.isDark(isSystemInDarkTheme())
    // Wallpaper colours are Android-only; the desktop shows the default preset instead.
    val palette = ThemePalettes.of(if (preset == ThemePreset.DYNAMIC) ThemePreset.DEFAULT else preset)
    val scheme = remember(preset, dark, pureBlack) {
        when {
            !dark -> palette.light.toColorScheme(dark = false)
            pureBlack -> palette.dark.pureBlack().toColorScheme(dark = true)
            else -> palette.dark.toColorScheme(dark = true)
        }
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalStatusColors provides if (dark) DarkStatusColors else LightStatusColors
    ) {
        MaterialTheme(colorScheme = scheme, typography = desktopTypography(), shapes = DesktopShapes, content = content)
    }
}
