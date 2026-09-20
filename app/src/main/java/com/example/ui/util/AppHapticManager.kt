package com.example.ui.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Provides haptic feedback patterns tailored for Android & Jetpack Compose interactions.
 * Covers task completion, item long-press, calendar navigation, and light touches.
 */
class AppHapticManager(
    private val context: Context,
    private val composeHaptics: HapticFeedback?,
    private val view: View?
) {
    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Haptic feedback when marking a task as complete.
     * Generates a crisp double-pulse / confirmation vibration.
     */
    fun onTaskCompleted() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                val timings = longArrayOf(0, 18, 50, 32)
                val amplitudes = intArrayOf(0, 180, 0, 255)
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(45)
            }
            view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } catch (_: Exception) {
            composeHaptics?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Haptic feedback when long-pressing an item or card.
     * Generates a distinct heavy click sensation.
     */
    fun onLongPress() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createOneShot(55, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(55)
            }
            view?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        } catch (_: Exception) {
            composeHaptics?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Haptic feedback when opening or transitioning to the Calendar view.
     * Generates an energetic tactile click.
     */
    fun onOpenCalendar() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createOneShot(25, 140))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(25)
            }
            view?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        } catch (_: Exception) {
            composeHaptics?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /**
     * Subtle tick feedback for date selection, chips, or minor switches.
     */
    fun onLightTick() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createOneShot(12, 90))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(12)
            }
            view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } catch (_: Exception) {
            composeHaptics?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
}

/**
 * Remembers an [AppHapticManager] instance in Compose.
 */
@Composable
fun rememberAppHaptic(): AppHapticManager {
    val context = LocalContext.current
    val composeHaptics = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(context, composeHaptics, view) {
        AppHapticManager(context, composeHaptics, view)
    }
}
