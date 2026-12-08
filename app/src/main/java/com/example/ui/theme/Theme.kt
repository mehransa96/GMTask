package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat

/** Whether this device offers wallpaper-based (Material You) colours. */
val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * The colour scheme for a preset; also used by the theme picker's previews. Every opaque dark
 * theme is pure black (the separate "pure black" option was folded into dark mode); Liquid Glass
 * presets are dark through their deep backdrop instead.
 */
fun colorSchemeFor(preset: ThemePreset, dark: Boolean, context: Context): ColorScheme =
    if (preset == ThemePreset.DYNAMIC && supportsDynamicColor) {
        if (dark) dynamicDarkColorScheme(context).let { d ->
            d.copy(
                background = Color.Black, surface = Color.Black, surfaceDim = Color.Black, surfaceContainerLowest = Color.Black,
                surfaceContainerLow = lerp(Color.Black, d.surfaceContainerLow, 0.75f),
                surfaceContainer = lerp(Color.Black, d.surfaceContainer, 0.85f)
            )
        } else dynamicLightColorScheme(context)
    } else {
        val palette = ThemePalettes.of(preset)
        val glass = ThemePalettes.glassSpecOf(preset)
        when {
            // Liquid Glass: translucent surfaces over the preset's backdrop (see GlassBackdrop).
            glass != null -> (if (dark) palette.dark else palette.light).asGlass(glass, dark).toColorScheme(dark)
            dark -> palette.dark.pureBlack().toColorScheme(dark = true)
            else -> palette.light.toColorScheme(dark = false)
        }
    }

/**
 * App theme: a colour preset (see [ThemePalettes]) in light or dark, with the app's typography
 * and shapes. Liquid Glass presets also provide [LocalGlassStyle]; the window's root draws their
 * backdrop with [GlassBackdrop]. Layout is always right-to-left.
 */
@Composable
fun TaskyarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    preset: ThemePreset = ThemePreset.DEFAULT,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = remember(preset, darkTheme) { colorSchemeFor(preset, darkTheme, context) }
    val glassStyle = remember(preset, darkTheme) { glassStyleFor(preset, darkTheme) }
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            activity?.window?.let { window ->
                // Edge-to-edge: bars are transparent; only their icon colour follows the theme.
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalStatusColors provides statusColorsFor(colorScheme),
        LocalGlassStyle provides glassStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
