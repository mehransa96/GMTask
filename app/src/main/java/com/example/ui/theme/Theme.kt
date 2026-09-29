package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat

// ============================================================================
// Professional & Minimal Material 3 Color Schemes
// ============================================================================

val LightColorScheme: ColorScheme = lightColorScheme(
    primary = BrandPrimaryLight,
    onPrimary = BrandOnPrimaryLight,
    primaryContainer = BrandPrimaryContainerLight,
    onPrimaryContainer = BrandOnPrimaryContainerLight,
    inversePrimary = BrandPrimaryDark,

    secondary = BrandSecondaryLight,
    onSecondary = BrandOnSecondaryLight,
    secondaryContainer = BrandSecondaryContainerLight,
    onSecondaryContainer = BrandOnSecondaryContainerLight,

    tertiary = BrandTertiaryLight,
    onTertiary = BrandOnTertiaryLight,
    tertiaryContainer = BrandTertiaryContainerLight,
    onTertiaryContainer = BrandOnTertiaryContainerLight,

    background = MinimalBackgroundLight,
    onBackground = MinimalOnBackgroundLight,

    surface = MinimalSurfaceLight,
    onSurface = MinimalOnSurfaceLight,
    surfaceVariant = MinimalSurfaceVariantLight,
    onSurfaceVariant = MinimalOnSurfaceVariantLight,
    surfaceTint = BrandPrimaryLight,
    inverseSurface = MinimalInverseSurfaceLight,
    inverseOnSurface = MinimalInverseOnSurfaceLight,

    surfaceDim = MinimalSurfaceDimLight,
    surfaceBright = MinimalSurfaceBrightLight,
    surfaceContainerLowest = MinimalSurfaceContainerLowestLight,
    surfaceContainerLow = MinimalSurfaceContainerLowLight,
    surfaceContainer = MinimalSurfaceContainerLight,
    surfaceContainerHigh = MinimalSurfaceContainerHighLight,
    surfaceContainerHighest = MinimalSurfaceContainerHighestLight,

    outline = MinimalOutlineLight,
    outlineVariant = MinimalOutlineVariantLight,
    scrim = Color(0xFF000000),

    error = MinimalErrorLight,
    onError = MinimalOnErrorLight,
    errorContainer = MinimalErrorContainerLight,
    onErrorContainer = MinimalOnErrorContainerLight
)

val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = BrandPrimaryDark,
    onPrimary = BrandOnPrimaryDark,
    primaryContainer = BrandPrimaryContainerDark,
    onPrimaryContainer = BrandOnPrimaryContainerDark,
    inversePrimary = BrandPrimaryLight,

    secondary = BrandSecondaryDark,
    onSecondary = BrandOnSecondaryDark,
    secondaryContainer = BrandSecondaryContainerDark,
    onSecondaryContainer = BrandOnSecondaryContainerDark,

    tertiary = BrandTertiaryDark,
    onTertiary = BrandOnTertiaryDark,
    tertiaryContainer = BrandTertiaryContainerDark,
    onTertiaryContainer = BrandOnTertiaryContainerDark,

    background = MinimalBackgroundDark,
    onBackground = MinimalOnBackgroundDark,

    surface = MinimalSurfaceDark,
    onSurface = MinimalOnSurfaceDark,
    surfaceVariant = MinimalSurfaceVariantDark,
    onSurfaceVariant = MinimalOnSurfaceVariantDark,
    surfaceTint = BrandPrimaryDark,
    inverseSurface = MinimalInverseSurfaceDark,
    inverseOnSurface = MinimalInverseOnSurfaceDark,

    surfaceDim = MinimalSurfaceDimDark,
    surfaceBright = MinimalSurfaceBrightDark,
    surfaceContainerLowest = MinimalSurfaceContainerLowestDark,
    surfaceContainerLow = MinimalSurfaceContainerLowDark,
    surfaceContainer = MinimalSurfaceContainerDark,
    surfaceContainerHigh = MinimalSurfaceContainerHighDark,
    surfaceContainerHighest = MinimalSurfaceContainerHighestDark,

    outline = MinimalOutlineDark,
    outlineVariant = MinimalOutlineVariantDark,
    scrim = Color(0xFF000000),

    error = MinimalErrorDark,
    onError = MinimalOnErrorDark,
    errorContainer = MinimalErrorContainerDark,
    onErrorContainer = MinimalOnErrorContainerDark
)

/**
 * TaskyarTheme applies the unified Material 3 ColorScheme, Typography, and Shapes
 * configured for an executive, minimal, and highly legible experience.
 */
@Composable
fun TaskyarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            activity?.window?.let { window ->
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.surface.toArgb()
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
