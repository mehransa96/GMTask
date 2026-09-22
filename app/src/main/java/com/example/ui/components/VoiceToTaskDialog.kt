package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.ai.AiTaskSuggestion
import com.example.ai.GeminiAiAssistant
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed class VoiceState {
    object Idle : VoiceState()
    object Listening : VoiceState()
    data class Processing(val spokenText: String) : VoiceState()
    data class Analyzing(val spokenText: String) : VoiceState()
    data class Success(val spokenText: String, val suggestion: AiTaskSuggestion) : VoiceState()
    data class Error(val message: String) : VoiceState()
}

@Composable
fun VoiceToTaskDialog(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    onSaveTask: (TaskEntity) -> Unit,
    onOpenManualEdit: ((TaskEntity) -> Unit)? = null
) {
    if (!isOpen) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var voiceState by remember { mutableStateOf<VoiceState>(VoiceState.Idle) }
    var recognizedText by remember { mutableStateOf("") }
    var soundLevel by remember { mutableFloatStateOf(0f) }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    // Interactive Preview State
    var previewTitle by remember { mutableStateOf("") }
    var previewDateJalali by remember { mutableStateOf("") }
    var previewTime by remember { mutableStateOf("10:00") }
    var previewPriority by remember { mutableStateOf(TaskPriority.HIGH) }
    var previewCategory by remember { mutableStateOf("کاری") }
    var previewHasAlarm by remember { mutableStateOf(true) }
    var isEditingTitle by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Fallback Intent Launcher for devices where direct Service is blocked or external recognizer is preferred
    val speechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull() ?: ""
            if (spoken.isNotBlank()) {
                recognizedText = spoken
                voiceState = VoiceState.Analyzing(spoken)
                coroutineScope.launch {
                    val sug = GeminiAiAssistant.analyzeTaskInput(spoken)
                    voiceState = VoiceState.Success(spoken, sug)
                }
            } else {
                voiceState = VoiceState.Error("صدایی تشخیص داده نشد. لطفاً دوباره امتحان کنید.")
            }
        } else {
            voiceState = VoiceState.Idle
        }
    }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            voiceState = VoiceState.Listening
        } else {
            voiceState = VoiceState.Error("برای استفاده از دستور صوتی، دسترسی به میکروفون ضروری است.")
        }
    }

    fun startListeningInternal() {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        try {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                speechRecognizer?.destroy()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                val listener = object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        voiceState = VoiceState.Listening
                    }

                    override fun onBeginningOfSpeech() {
                        voiceState = VoiceState.Listening
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        soundLevel = rmsdB.coerceIn(0f, 10f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        voiceState = VoiceState.Processing(recognizedText)
                    }

                    override fun onError(error: Int) {
                        // Fallback to speech intent if speech recognizer throws on certain devices
                        val errMsg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "صدایی تشخیص داده نشد."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "زمان صحبت به پایان رسید."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "خطای اتصال به اینترنت برای تشخیص گفتار."
                            SpeechRecognizer.ERROR_AUDIO -> "خطای ضبط صدا از میکروفون."
                            else -> "عدم امکان اتصال به سرویس گفتار."
                        }

                        if (recognizedText.isNotBlank()) {
                            // If we already have partial text, analyze it
                            voiceState = VoiceState.Analyzing(recognizedText)
                            coroutineScope.launch {
                                val sug = GeminiAiAssistant.analyzeTaskInput(recognizedText)
                                voiceState = VoiceState.Success(recognizedText, sug)
                            }
                        } else {
                            voiceState = VoiceState.Error(errMsg)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull() ?: recognizedText
                        if (text.isNotBlank()) {
                            recognizedText = text
                            voiceState = VoiceState.Analyzing(text)
                            coroutineScope.launch {
                                val sug = GeminiAiAssistant.analyzeTaskInput(text)
                                voiceState = VoiceState.Success(text, sug)
                            }
                        } else {
                            voiceState = VoiceState.Error("صدایی تشخیص داده نشد. لطفاً دوباره تلاش کنید.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        matches?.firstOrNull()?.let { partial ->
                            if (partial.isNotBlank()) {
                                recognizedText = partial
                            }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                }

                recognizer.setRecognitionListener(listener)

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }

                recognizer.startListening(intent)
                voiceState = VoiceState.Listening
            } else {
                // Launch System Recognition Intent directly
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "وظیفه خود را بیان کنید...")
                }
                speechIntentLauncher.launch(intent)
            }
        } catch (e: Exception) {
            voiceState = VoiceState.Error("خطا در اجرای میکروفون: ${e.localizedMessage}")
        }
    }

    fun stopListeningInternal() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            // ignore
        }
    }

    // Auto-start listening on launch
    LaunchedEffect(isOpen) {
        recognizedText = ""
        soundLevel = 0f
        voiceState = VoiceState.Idle
        delay(150)
        startListeningInternal()
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    Dialog(
        onDismissRequest = {
            stopListeningInternal()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "ثبت صوتی وظیفه با هوش مصنوعی",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "طبیعی صحبت کنید، جمینای جزئیات را استخراج می‌کند",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            stopListeningInternal()
                            onDismiss()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Interactive Content Area Based on State
                when (val state = voiceState) {
                    is VoiceState.Idle, is VoiceState.Listening, is VoiceState.Processing -> {
                        // Pulsing Wave Microphone Animation
                        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                        val pulseScale by infiniteTransition.animateFloat(
                            initialValue = 1f,
                            targetValue = 1.25f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(900, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "micScale"
                        )

                        val animatedWaveAlpha by infiniteTransition.animateFloat(
                            initialValue = 0.4f,
                            targetValue = 0.05f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(900, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "waveAlpha"
                        )

                        Box(
                            modifier = Modifier.size(130.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Sound ripple circle
                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .scale(if (state is VoiceState.Listening) (1f + (soundLevel / 15f)) * pulseScale else 1f)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = animatedWaveAlpha))
                            )

                            // Inner circle button
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state is VoiceState.Listening) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primaryContainer
                                    )
                                    .clickable {
                                        if (state is VoiceState.Listening) {
                                            stopListeningInternal()
                                            if (recognizedText.isNotBlank()) {
                                                voiceState = VoiceState.Analyzing(recognizedText)
                                                coroutineScope.launch {
                                                    val sug = GeminiAiAssistant.analyzeTaskInput(recognizedText)
                                                    voiceState = VoiceState.Success(recognizedText, sug)
                                                }
                                            }
                                        } else {
                                            startListeningInternal()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state is VoiceState.Listening) Icons.Default.Mic else Icons.Default.MicNone,
                                    contentDescription = "میکروفون",
                                    tint = if (state is VoiceState.Listening) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = when (state) {
                                is VoiceState.Listening -> "در حال گوش دادن... بگویید:"
                                is VoiceState.Processing -> "در حال دریافت صدا..."
                                else -> "برای شروع صحبت روی میکروفون بزنید"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Spoken Text or Hint
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (recognizedText.isNotBlank()) "«$recognizedText»"
                                else "مثال: «فردا ساعت ۴ بعد از ظهر جلسه کاری فوری با مدیر»",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (recognizedText.isNotBlank()) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (recognizedText.isNotBlank()) {
                                Button(
                                    onClick = {
                                        stopListeningInternal()
                                        voiceState = VoiceState.Analyzing(recognizedText)
                                        coroutineScope.launch {
                                            val sug = GeminiAiAssistant.analyzeTaskInput(recognizedText)
                                            voiceState = VoiceState.Success(recognizedText, sug)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تحلیل با هوش مصنوعی")
                                }
                            }

                            // Direct System Dialog fallback button
                            OutlinedButton(
                                onClick = {
                                    stopListeningInternal()
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "وظیفه خود را بیان کنید...")
                                    }
                                    speechIntentLauncher.launch(intent)
                                }
                            ) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("پنجره ضبط صدا")
                            }
                        }
                    }

                    is VoiceState.Analyzing -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 20.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "هوش مصنوعی جمینای در حال استخراج جزئیات...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "«${state.spokenText}»",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is VoiceState.Success -> {
                        val sug = state.suggestion

                        LaunchedEffect(sug) {
                            previewTitle = sug.title
                            previewDateJalali = sug.suggestedDateJalali
                            previewTime = sug.suggestedTime
                            previewPriority = sug.priority
                            previewCategory = sug.category
                            previewHasAlarm = sug.hasAlarm
                        }

                        val openTimePicker = {
                            val (h, m) = try {
                                val parts = previewTime.split(":")
                                parts[0].toInt() to parts[1].toInt()
                            } catch (e: Exception) {
                                10 to 0
                            }
                            android.app.TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    previewTime = String.format(java.util.Locale.US, "%02d:%02d", hourOfDay, minute)
                                },
                                h,
                                m,
                                true
                            ).show()
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    // Spoken sentence quote
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "گفتار شما: «${state.spokenText}»",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                                    // Editable Title
                                    if (isEditingTitle) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = previewTitle,
                                                onValueChange = { previewTitle = it },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            IconButton(onClick = { isEditingTitle = false }) {
                                                Icon(Icons.Default.Check, contentDescription = "تایید عنوان", tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { isEditingTitle = true },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = previewTitle.ifBlank { sug.title },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "ویرایش عنوان",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Interactive Badges Grid (قابلیت تپ برای اصلاح سریع تاریخ یا ساعت)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Due Date (Tappable -> PersianDatePickerDialog)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                            modifier = Modifier.clickable { showDatePicker = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.CalendarToday,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(previewDateJalali.ifBlank { sug.suggestedDateJalali }, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }

                                        // Due Time (Tappable -> TimePickerDialog)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                            modifier = Modifier.clickable { openTimePicker() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(previewTime, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }

                                        // Priority Badge (Tappable -> Cycle priority)
                                        val (pColor, pTitle) = when (previewPriority) {
                                            TaskPriority.URGENT -> UrgentRed to "فوری"
                                            TaskPriority.HIGH -> HighOrange to "بالا"
                                            TaskPriority.MEDIUM -> MediumAmber to "متوسط"
                                            TaskPriority.LOW -> LowEmerald to "پایین"
                                        }

                                        val nextPriority = when (previewPriority) {
                                            TaskPriority.LOW -> TaskPriority.MEDIUM
                                            TaskPriority.MEDIUM -> TaskPriority.HIGH
                                            TaskPriority.HIGH -> TaskPriority.URGENT
                                            TaskPriority.URGENT -> TaskPriority.LOW
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = pColor.copy(alpha = 0.15f),
                                            border = BorderStroke(1.dp, pColor.copy(alpha = 0.4f)),
                                            modifier = Modifier.clickable { previewPriority = nextPriority }
                                        ) {
                                            Text(
                                                text = pTitle,
                                                color = pColor,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                                            )
                                        }

                                        // Category Badge (Tappable -> Cycle category)
                                        val categoryOptions = listOf("کاری", "شخصی", "تحصیلی", "خرید", "سلامت", "عمومی")
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.clickable {
                                                val nextIdx = (categoryOptions.indexOf(previewCategory) + 1) % categoryOptions.size
                                                previewCategory = categoryOptions[nextIdx]
                                            }
                                        ) {
                                            Text(
                                                text = previewCategory,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // AI Reasoning note
                                    Text(
                                        text = "💡 ${sug.reasoning}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Speak again
                                OutlinedIconButton(
                                    onClick = {
                                        recognizedText = ""
                                        startListeningInternal()
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "صحبت مجدد")
                                }

                                // Manual Edit button
                                if (onOpenManualEdit != null) {
                                    OutlinedButton(
                                        onClick = {
                                            val entity = TaskEntity(
                                                title = previewTitle.ifBlank { sug.title },
                                                description = "ثبت شده با هوش مصنوعی (صوتی)",
                                                dueDateJalali = previewDateJalali.ifBlank { sug.suggestedDateJalali },
                                                dueTime = previewTime,
                                                priority = previewPriority,
                                                category = previewCategory,
                                                hasAlarm = previewHasAlarm
                                            )
                                            onOpenManualEdit(entity)
                                            onDismiss()
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ویرایش", fontSize = 13.sp)
                                    }
                                }

                                // Confirm and Save directly
                                Button(
                                    onClick = {
                                        val entity = TaskEntity(
                                            title = previewTitle.ifBlank { sug.title },
                                            description = "ثبت شده با هوش مصنوعی (صوتی)",
                                            dueDateJalali = previewDateJalali.ifBlank { sug.suggestedDateJalali },
                                            dueTime = previewTime,
                                            priority = previewPriority,
                                            category = previewCategory,
                                            hasAlarm = previewHasAlarm
                                        )
                                        onSaveTask(entity)
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1.3f)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ثبت وظیفه", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }

                        if (showDatePicker) {
                            val initial = remember(previewDateJalali) {
                                JalaliDate.parse(previewDateJalali) ?: JalaliCalendar.now()
                            }
                            PersianDatePickerDialog(
                                initialDate = initial,
                                onDismiss = { showDatePicker = false },
                                onDateSelected = { selected ->
                                    previewDateJalali = selected.formatNumeric(false)
                                    showDatePicker = false
                                }
                            )
                        }
                    }

                    is VoiceState.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MicOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        recognizedText = ""
                                        startListeningInternal()
                                    }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تلاش مجدد")
                                }

                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "وظیفه خود را بیان کنید...")
                                        }
                                        speechIntentLauncher.launch(intent)
                                    }
                                ) {
                                    Text("پنجره صوتی سیستم")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
