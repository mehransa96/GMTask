package com.example.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.SoundEffectConstants

object SoundEffectManager {
    private var toneGenerator: ToneGenerator? = null

    init {
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 40)
        } catch (_: Throwable) {
            toneGenerator = null
        }
    }

    /**
     * Plays a pleasant, subtle mechanical/melodic feedback sound when a task is completed.
     */
    fun playTaskCompletionSound(context: Context) {
        try {
            if (toneGenerator != null) {
                // Melodic double-beep tone with short duration (90ms)
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 90)
            } else {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                audioManager?.playSoundEffect(SoundEffectConstants.CLICK, 0.9f)
            }
        } catch (_: Throwable) {
            try {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                audioManager?.playSoundEffect(SoundEffectConstants.CLICK, 0.9f)
            } catch (_: Throwable) {
                // Silent fallback
            }
        }
    }
}
