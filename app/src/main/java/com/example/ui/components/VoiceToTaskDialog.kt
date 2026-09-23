package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.data.TaskCategories
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed class VoiceState {
    object Idle : VoiceState()
    object PermissionRequired : VoiceState()
    object Listening : VoiceState()
    data class Processing(val spokenText: String) : VoiceState()
    data class Analyzing(val spokenText: String) : VoiceState()
    data class Success(val spokenText: String, val suggestion: AiTaskSuggestion) : VoiceState()
    data class Error(val message: String, val isPermissionDenied: Boolean = false) : VoiceState()
}

@Composable
fun VoiceToTaskDialog(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    onSaveTask: (TaskEntity) -> Unit,
    initialDate: JalaliDate? = null,
    onOpenManualEdit: ((TaskEntity) -> Unit)? = null,
    onVoiceCommandCaptured: ((String) -> Unit)? = null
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

    val defaultDateStr = remember(initialDate) {
        initialDate?.formatNumeric(false) ?: JalaliCalendar.now().formatNumeric(false)
    }

    // Interactive Preview State
    var previewTitle by remember { mutableStateOf("") }
    var previewDateJalali by remember { mutableStateOf(defaultDateStr) }
    var previewTime by remember { mutableStateOf("10:00") }
    var previewPriority by remember { mutableStateOf(TaskPriority.HIGH) }
    var previewCategory by remember { mutableStateOf("کاری") }
    var previewHasAlarm by remember { mutableStateOf(true) }
    var isEditingTitle by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Fallback Intent Launcher for devices where direct Service is blocked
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

    var triggerStartListening by remember { mutableStateOf(false) }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            voiceState = VoiceState.Listening
            triggerStartListening = true
        } else {
            voiceState = VoiceState.Error(
                message = "دسترسی به میکروفون تایید نشد. برای ثبت صوتی وظایف، لطفاً از تنظیمات برنامه اجازه دسترسی به میکروفون را فعال نمایید.",
                isPermissionDenied = true
            )
        }
    }

    fun stopListeningInternal() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            // ignore
        }
    }

    fun startListeningInternal() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            hasPermission = false
            voiceState = VoiceState.PermissionRequired
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        hasPermission = true
        voiceState = VoiceState.Listening
        recognizedText = ""
        soundLevel = 0f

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
                        val errMsg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "خطای ضبط صدا از میکروفون."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "دسترسی به میکروفون داده نشده است."
                            SpeechRecognizer.ERROR_NO_MATCH -> "صدایی تشخیص داده نشد. لطفاً شفاف‌تر صحبت کنید."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "صدایی شنیده نشد. زمان صحبت به پایان رسید."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "خطای اتصال به اینترنت برای تشخیص گفتار."
                            else -> "عدم امکان تشخیص گفتار با سرویس جاری ($error)."
                        }

                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            hasPermission = false
                            voiceState = VoiceState.Error(errMsg, isPermissionDenied = true)
                            return
                        }

                        if (recognizedText.isNotBlank()) {
                            // If partial text already exists, proceed to analyze it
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
            voiceState = VoiceState.Error("خطا در راه‌اندازی میکروفون: ${e.localizedMessage}")
        }
    }

    // Effect to start listening when permission is newly granted
    LaunchedEffect(triggerStartListening) {
        if (triggerStartListening) {
            triggerStartListening = false
            delay(100)
            startListeningInternal()
        }
    }

    // Auto-check permission & start listening on initial open
    LaunchedEffect(isOpen) {
        if (!isOpen) return@LaunchedEffect
        recognizedText = ""
        soundLevel = 0f
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        hasPermission = granted
        if (granted) {
            voiceState = VoiceState.Listening
            delay(150)
            startListeningInternal()
        } else {
            voiceState = VoiceState.PermissionRequired
        }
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
                .fillMaxWidth(0.94f)
                .wrapContentHeight()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "ثبت صوتی وظایف با صدا",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "صحبت کنید، وظیفه فوراً ایجاد می‌شود",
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
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Interactive Content Area Based on State
                when (val state = voiceState) {
                    is VoiceState.PermissionRequired -> {
                        PermissionRequiredContent(
                            onRequestPermission = {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onOpenSettings = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }
                        )
                    }

                    is VoiceState.Idle, is VoiceState.Listening, is VoiceState.Processing -> {
                        // Pulsing Wave Microphone Animation
                        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                        val pulseScale by infiniteTransition.animateFloat(
                            initialValue = 1f,
                            targetValue = 1.22f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(900, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "micScale"
                        )

                        val animatedWaveAlpha by infiniteTransition.animateFloat(
                            initialValue = 0.35f,
                            targetValue = 0.05f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(900, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "waveAlpha"
                        )

                        Box(
                            modifier = Modifier.size(136.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Sound ripple circle
                            Box(
                                modifier = Modifier
                                    .size(126.dp)
                                    .scale(if (state is VoiceState.Listening) (1f + (soundLevel / 16f)) * pulseScale else 1f)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = animatedWaveAlpha))
                            )

                            // Inner circle button
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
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
                                    }
                                    .testTag("voice_dialog_mic_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state is VoiceState.Listening) Icons.Default.Mic else Icons.Default.MicNone,
                                    contentDescription = if (state is VoiceState.Listening) "توقف ضبط صدا" else "شروع ضبط صدا",
                                    tint = if (state is VoiceState.Listening) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Live Reactive Audio Equalizer
                        AudioEqualizerVisualizer(
                            soundLevel = soundLevel,
                            isListening = state is VoiceState.Listening,
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(26.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = when (state) {
                                is VoiceState.Listening -> "در حال گوش دادن به صدای شما..."
                                is VoiceState.Processing -> "در حال پردازش گفتار..."
                                else -> "برای شروع صحبت روی میکروفون بزنید"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Spoken Text or Live Transcription Box
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                1.dp,
                                if (recognizedText.isNotBlank()) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (recognizedText.isNotBlank()) "«$recognizedText»"
                                else "مثال: «فردا ساعت ۴ بعد از ظهر جلسه با تیم فنی اولویت فوری»",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (recognizedText.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (recognizedText.isNotBlank()) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Fast Action Buttons Row
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (recognizedText.isNotBlank()) {
                                // 1-Tap Quick Direct Save (Instant Input Speed)
                                Button(
                                    onClick = {
                                        stopListeningInternal()
                                        val quickTask = TaskEntity(
                                            title = recognizedText.trim(),
                                            description = "ثبت شده با گفتار صوتی سریع",
                                            dueDateJalali = previewDateJalali.ifBlank { defaultDateStr },
                                            dueTime = "10:00",
                                            priority = TaskPriority.HIGH,
                                            category = "عمومی",
                                            categoryColor = TaskCategories.getColorHex("عمومی"),
                                            hasAlarm = true
                                        )
                                        onVoiceCommandCaptured?.invoke(recognizedText)
                                        onSaveTask(quickTask)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("btn_quick_save_voice_task")
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ثبت سریع ۱ ثانیه‌ای وظیفه", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }

                                // Smart AI Extraction
                                OutlinedButton(
                                    onClick = {
                                        stopListeningInternal()
                                        voiceState = VoiceState.Analyzing(recognizedText)
                                        coroutineScope.launch {
                                            val sug = GeminiAiAssistant.analyzeTaskInput(recognizedText)
                                            voiceState = VoiceState.Success(recognizedText, sug)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تحلیل هوشمند زمان‌بندی و اولویت با هوش مصنوعی", fontSize = 12.sp)
                                }
                            }

                            // Fallback to System Speech Recognizer Window
                            TextButton(
                                onClick = {
                                    stopListeningInternal()
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "وظیفه خود را بیان کنید...")
                                    }
                                    speechIntentLauncher.launch(intent)
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("استفاده از پنجره صوتی سیستم", fontSize = 12.sp)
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
                                text = "هوش مصنوعی در حال استخراج جزئیات...",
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
                            previewDateJalali = sug.suggestedDateJalali.ifBlank { defaultDateStr }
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
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "ویرایش عنوان",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Badges Row (Date, Time, Priority, Category)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Date Badge
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.clickable { showDatePicker = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(12.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(previewDateJalali.ifBlank { sug.suggestedDateJalali }, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        // Time Badge
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.clickable { openTimePicker() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(12.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(previewTime, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        // Priority Badge (Tappable -> Cycle priority)
                                        val (pTitle, pColor: Color, nextPriority) = when (previewPriority) {
                                            TaskPriority.LOW -> Triple("عادی", LowEmerald, TaskPriority.MEDIUM)
                                            TaskPriority.MEDIUM -> Triple("متوسط", MediumAmber, TaskPriority.HIGH)
                                            TaskPriority.HIGH -> Triple("مهم", HighOrange, TaskPriority.URGENT)
                                            TaskPriority.URGENT -> Triple("فوری", UrgentRed, TaskPriority.LOW)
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
                                            if (recognizedText.isNotBlank()) {
                                                onVoiceCommandCaptured?.invoke(recognizedText)
                                            }
                                            val entity = TaskEntity(
                                                title = previewTitle.ifBlank { sug.title },
                                                description = "ثبت شده با صوت و هوش مصنوعی",
                                                dueDateJalali = previewDateJalali.ifBlank { sug.suggestedDateJalali },
                                                dueTime = previewTime,
                                                priority = previewPriority,
                                                category = previewCategory,
                                                categoryColor = TaskCategories.getColorHex(previewCategory),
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
                                        if (recognizedText.isNotBlank()) {
                                            onVoiceCommandCaptured?.invoke(recognizedText)
                                        }
                                        val entity = TaskEntity(
                                            title = previewTitle.ifBlank { sug.title },
                                            description = "ثبت شده با صوت و هوش مصنوعی",
                                            dueDateJalali = previewDateJalali.ifBlank { sug.suggestedDateJalali },
                                            dueTime = previewTime,
                                            priority = previewPriority,
                                            category = previewCategory,
                                            categoryColor = TaskCategories.getColorHex(previewCategory),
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        recognizedText = ""
                                        startListeningInternal()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تلاش مجدد")
                                }

                                if (state.isPermissionDenied) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            }
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("تنظیمات")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "وظیفه خود را بیان کنید...")
                                            }
                                            speechIntentLauncher.launch(intent)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("پنجره سیستم", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRequiredContent(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(76.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "دسترسی به میکروفون",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "برای تبدیل سریع گفتار شما به وظیفه و سرعت‌بخشی به ثبت کارها بدون نیاز به تایپ دستی، دسترسی به میکروفون الزامی است.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grant_mic_permission_btn")
        ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("تایید و فعال‌سازی میکروفون", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("تنظیمات برنامه در اندروید", fontSize = 12.sp)
        }
    }
}

/**
 * Animated 7-bar equalizer that reacts dynamically to microphone RMS dB sound level
 */
@Composable
private fun AudioEqualizerVisualizer(
    soundLevel: Float,
    isListening: Boolean,
    modifier: Modifier = Modifier
) {
    val barCount = 7
    val infiniteTransition = rememberInfiniteTransition(label = "equalizer_bars")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "anim_phase"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val normalizedLevel = (soundLevel / 10f).coerceIn(0f, 1f)

        for (i in 0 until barCount) {
            val offset = (i * 0.7f)
            val sineVal = if (isListening) kotlin.math.abs(kotlin.math.sin(animPhase + offset)).toFloat() else 0.15f
            val dynamicHeightFraction = if (isListening) {
                (0.2f + (sineVal * 0.35f) + (normalizedLevel * 0.45f)).coerceIn(0.15f, 1f)
            } else {
                0.15f
            }

            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(fraction = dynamicHeightFraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (isListening) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}
