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
import com.example.ui.theme.statusColorsFor
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePalettes
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.toColorScheme
import com.example.ui.theme.asGlass
import com.example.ui.theme.glassStyleFor
import com.example.ui.theme.LocalGlassStyle

/** Vazirmatn (bundled) for Persian and Latin text, as in the Android app. */
val Vazirmatn = FontFamily(
    Font("font/vazirmatn_regular.ttf", FontWeight.Normal),
    Font("font/vazirmatn_medium.ttf", FontWeight.Medium),
    Font("font/vazirmatn_semibold.ttf", FontWeight.SemiBold),
    Font("font/vazirmatn_bold.ttf", FontWeight.Bold),
    Font("font/vazirmatn_extrabold.ttf", FontWeight.ExtraBold),
    Font("font/vazirmatn_extrabold.ttf", FontWeight.Black)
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

/** The same presets as the Android app (ThemePalettes, Liquid Glass included), right-to-left. */
@Composable
fun DesktopTheme(preset: ThemePreset, mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = mode.isDark(isSystemInDarkTheme())
    // Wallpaper colours are Android-only; the desktop shows the default preset instead.
    val palette = ThemePalettes.of(if (preset == ThemePreset.DYNAMIC) ThemePreset.DEFAULT else preset)
    // Opaque presets are pure black in dark mode, as on the phone; Liquid Glass presets draw
    // translucent surfaces over their backdrop (AppShell paints it).
    val glass = ThemePalettes.glassSpecOf(preset)
    val scheme = remember(preset, dark) {
        when {
            glass != null -> (if (dark) palette.dark else palette.light).asGlass(glass, dark).toColorScheme(dark)
            dark -> palette.dark.pureBlack().toColorScheme(dark = true)
            else -> palette.light.toColorScheme(dark = false)
        }
    }
    val glassStyle = remember(preset, dark) { glassStyleFor(preset, dark) }
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalStatusColors provides statusColorsFor(scheme),
        LocalGlassStyle provides glassStyle
    ) {
        MaterialTheme(colorScheme = scheme, typography = desktopTypography(), shapes = DesktopShapes, content = content)
    }
}
