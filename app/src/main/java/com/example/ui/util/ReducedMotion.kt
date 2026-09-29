package com.example.ui.util

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * True when the user has turned animations off ("Remove animations" in Accessibility, or
 * animator duration scale 0 in Developer options). Decorative motion — confetti, looping
 * celebrations, pulses — should be skipped; information must still be shown.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        isReducedMotion(scale)
    }
}

/** Android disables animations by setting the animator duration scale to 0. */
fun isReducedMotion(animatorDurationScale: Float): Boolean = animatorDurationScale == 0f
