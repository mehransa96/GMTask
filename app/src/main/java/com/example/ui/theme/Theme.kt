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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat

/** Whether this device offers wallpaper-based (Material You) colours. */
val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** The colour scheme for a preset; also used by the theme picker's previews. */
fun colorSchemeFor(preset: ThemePreset, dark: Boolean, pureBlack: Boolean, context: Context): ColorScheme =
    if (preset == ThemePreset.DYNAMIC && supportsDynamicColor) {
        val dynamic = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (dark && pureBlack) dynamic.copy(
            background = Color.Black, surface = Color.Black, surfaceDim = Color.Black, surfaceContainerLowest = Color.Black
        ) else dynamic
    } else {
        val palette = ThemePalettes.of(preset)
        when {
            !dark -> palette.light.toColorScheme(dark = false)
            pureBlack -> palette.dark.pureBlack().toColorScheme(dark = true)
            else -> palette.dark.toColorScheme(dark = true)
        }
    }

/**
 * App theme: a colour preset (see [ThemePalettes]) in light or dark, optionally pure black in
 * dark mode, with the app's typography and shapes. Layout is always right-to-left.
 */
@Composable
fun TaskyarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    preset: ThemePreset = ThemePreset.DEFAULT,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = remember(preset, darkTheme, pureBlack) { colorSchemeFor(preset, darkTheme, pureBlack, context) }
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
        LocalStatusColors provides if (darkTheme) DarkStatusColors else LightStatusColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
