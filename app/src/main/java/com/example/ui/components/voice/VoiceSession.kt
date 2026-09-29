package com.example.ui.components.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.example.ai.AiTaskSuggestion
import com.example.ai.GeminiAiAssistant
import com.example.ai.LocalTaskParser
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal sealed interface VoiceState {
    /** Not recording; the user can tap the microphone. */
    data object Idle : VoiceState
    data object PermissionRequired : VoiceState
    data object Listening : VoiceState
    /** Recording stopped; waiting for the recognizer's final result. */
    data object Processing : VoiceState
    data class Analyzing(val spokenText: String) : VoiceState
    data class Ready(val spokenText: String, val reasoning: String) : VoiceState
    data class Error(val message: String, val isPermissionDenied: Boolean = false) : VoiceState
}

/** What the dialog must do after [VoiceSession.start]. */
internal enum class StartOutcome { STARTED, NEEDS_PERMISSION, USE_SYSTEM_DIALOG }

/**
 * Owns the [SpeechRecognizer] and the single analysis job of one voice dialog.
 *
 * Every path that ends recording (final result, error with a partial transcript, the system
 * dialog) goes through [analyze], which ignores repeats of the text it is already working
 * on. Previously stopping manually analysed the partial text and the late `onResults`
 * analysed it again, so two requests raced and the slower one overwrote the user's edits.
 */
internal class VoiceSession(
    private val context: Context,
    private val scope: CoroutineScope,
    private val defaultDate: JalaliDate?
) : RecognitionListener {

    var state by mutableStateOf<VoiceState>(
        if (hasPermission()) VoiceState.Idle else VoiceState.PermissionRequired
    )
        private set

    /** Live (partial) transcript while listening. */
    var transcript by mutableStateOf("")
        private set

    /** Microphone level in 0..10. */
    var soundLevel by mutableFloatStateOf(0f)
        private set

    /** The editable result once [state] is [VoiceState.Ready]. */
    var draft by mutableStateOf<VoiceTaskDraft?>(null)
        private set

    private var recognizer: SpeechRecognizer? = null
    private var analysisJob: Job? = null
    private var analyzedText: String? = null
    private var released = false

    private val fallbackDate: JalaliDate get() = defaultDate ?: JalaliCalendar.now()

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Starts in-app recognition, or tells the caller what it has to launch instead. */
    fun start(): StartOutcome {
        if (!hasPermission()) {
            state = VoiceState.PermissionRequired
            return StartOutcome.NEEDS_PERMISSION
        }
        resetResult()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return StartOutcome.USE_SYSTEM_DIALOG
        return try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(this)
                it.startListening(recognizerIntent(partialResults = true))
            }
            state = VoiceState.Listening
            StartOutcome.STARTED
        } catch (e: Exception) {
            state = VoiceState.Error("راه‌اندازی تشخیص گفتار ممکن نشد. از پنجره صوتی سیستم استفاده کنید.")
            StartOutcome.STARTED
        }
    }

    /** Ends recording; the final text arrives through [onResults] or [onError]. */
    fun stop() {
        if (state != VoiceState.Listening) return
        state = VoiceState.Processing
        runCatching { recognizer?.stopListening() }
    }

    /** The system recognizer activity is about to take over the microphone. */
    fun pauseForSystemDialog() {
        runCatching { recognizer?.cancel() }
        if (state == VoiceState.Listening || state == VoiceState.Processing) state = VoiceState.Idle
    }

    fun onPermissionResult(granted: Boolean) {
        state = if (granted) {
            VoiceState.Idle
        } else {
            VoiceState.Error(
                message = "دسترسی به میکروفون داده نشد. برای ثبت صوتی، اجازه میکروفون را از تنظیمات برنامه فعال کنید.",
                isPermissionDenied = true
            )
        }
    }

    fun onSystemDialogResult(spoken: String?) {
        when {
            !spoken.isNullOrBlank() -> analyze(spoken)
            state is VoiceState.Ready -> Unit // cancelled after a successful result: keep it
            else -> state = VoiceState.Error("صدایی تشخیص داده نشد. لطفاً دوباره امتحان کنید.")
        }
    }

    fun onSystemDialogUnavailable() {
        state = VoiceState.Error("سرویس تشخیص گفتار روی این دستگاه در دسترس نیست. می‌توانید وظیفه را تایپ کنید.")
    }

    fun analyze(text: String) {
        val spoken = text.trim()
        if (spoken.isEmpty() || released) return
        if (spoken == analyzedText && (analysisJob?.isActive == true || state is VoiceState.Ready)) return
        analyzedText = spoken
        transcript = spoken
        runCatching { recognizer?.cancel() }
        analysisJob?.cancel()
        state = VoiceState.Analyzing(spoken)
        analysisJob = scope.launch {
            val suggestion = try {
                GeminiAiAssistant.analyzeTaskInput(spoken, defaultDate = fallbackDate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LocalTaskParser.parse(spoken, JalaliCalendar.now(), fallbackDate)
            }
            showResult(spoken, suggestion)
        }
    }

    /** Parses on-device without waiting for an AI provider ("quick save"). */
    fun quickDraft(): VoiceTaskDraft? {
        val spoken = transcript.trim().ifEmpty { return null }
        return VoiceTaskDraft.from(LocalTaskParser.parse(spoken, JalaliCalendar.now(), fallbackDate), fallbackDate)
    }

    fun updateDraft(transform: (VoiceTaskDraft) -> VoiceTaskDraft) {
        draft = draft?.let(transform)
    }

    fun release() {
        released = true
        analysisJob?.cancel()
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun showResult(spoken: String, suggestion: AiTaskSuggestion) {
        draft = VoiceTaskDraft.from(suggestion, fallbackDate)
        state = VoiceState.Ready(spoken, suggestion.reasoning)
    }

    private fun resetResult() {
        analysisJob?.cancel()
        analyzedText = null
        transcript = ""
        soundLevel = 0f
        draft = null
    }

    // --- RecognitionListener -------------------------------------------------------------

    override fun onReadyForSpeech(params: Bundle?) = Unit
    override fun onBeginningOfSpeech() = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    override fun onRmsChanged(rmsdB: Float) {
        soundLevel = rmsdB.coerceIn(0f, 10f)
    }

    override fun onEndOfSpeech() {
        if (state == VoiceState.Listening) state = VoiceState.Processing
    }

    override fun onPartialResults(partialResults: Bundle?) {
        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { transcript = it }
    }

    override fun onResults(results: Bundle?) {
        if (released || (state != VoiceState.Listening && state != VoiceState.Processing)) return
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            ?.takeIf { it.isNotBlank() } ?: transcript
        if (text.isNotBlank()) analyze(text)
        else state = VoiceState.Error("صدایی تشخیص داده نشد. لطفاً دوباره تلاش کنید.")
    }

    override fun onError(error: Int) {
        // Only a recording in progress can fail; cancel() also reports an error we ignore.
        if (released || (state != VoiceState.Listening && state != VoiceState.Processing)) return
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            state = VoiceState.Error("دسترسی به میکروفون داده نشده است.", isPermissionDenied = true)
            return
        }
        // Keep what was heard before the error instead of discarding it.
        if (transcript.isNotBlank()) {
            analyze(transcript)
            return
        }
        state = VoiceState.Error(errorMessage(error))
    }

    companion object {
        fun recognizerIntent(partialResults: Boolean = false): Intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (partialResults) {
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                } else {
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "وظیفه خود را بیان کنید...")
                }
            }

        private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        private const val ERROR_LANGUAGE_UNAVAILABLE = 13

        fun errorMessage(error: Int): String = when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "خطا در ضبط صدا از میکروفون."
            SpeechRecognizer.ERROR_NO_MATCH -> "صدایی تشخیص داده نشد. لطفاً شفاف‌تر صحبت کنید."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "صدایی شنیده نشد. دوباره تلاش کنید."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "تشخیص گفتار به اینترنت نیاز دارد؛ اتصال را بررسی کنید."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "سرویس تشخیص گفتار مشغول است؛ کمی بعد تلاش کنید."
            ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE ->
                "زبان فارسی در سرویس تشخیص گفتار این دستگاه نصب نیست. از پنجره صوتی سیستم استفاده کنید."
            else -> "تشخیص گفتار با خطا مواجه شد. دوباره تلاش کنید یا از پنجره صوتی سیستم استفاده کنید."
        }
    }
}
