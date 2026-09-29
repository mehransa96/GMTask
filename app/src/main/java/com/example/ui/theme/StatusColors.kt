package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic colours Material's scheme has no slot for. Each has a light and a dark value, so
 * status chips stay readable and do not glare in dark mode (previously they were fixed light
 * pastels with dark text, and holiday red was redefined in several files).
 */
@Immutable
data class StatusColors(
    /** Success text/icons on the normal surface (synced, signed in, saved). */
    val success: Color,
    /** Background of a success chip or banner. */
    val successContainer: Color,
    /** Text/icons on [successContainer]. */
    val onSuccessContainer: Color,
    /** Official holidays and Fridays in calendars. */
    val holiday: Color
)

val LightStatusColors = StatusColors(
    success = Color(0xFF059669),
    successContainer = Color(0xFFD1FAE5),
    onSuccessContainer = Color(0xFF065F46),
    holiday = Color(0xFFE53935)
)

val DarkStatusColors = StatusColors(
    success = Color(0xFF34D399),
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Color(0xFFA7F3D0),
    holiday = Color(0xFFEF5350)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

/** App-specific theme values alongside [androidx.compose.material3.MaterialTheme]. */
object AppTheme {
    val status: StatusColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStatusColors.current
}
