package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.ui.components.voice.PermissionRequiredContent
import com.example.ui.components.voice.StartOutcome
import com.example.ui.components.voice.VoiceAnalyzingContent
import com.example.ui.components.voice.VoiceDraftPreview
import com.example.ui.components.voice.VoiceErrorContent
import com.example.ui.components.voice.VoiceListeningContent
import com.example.ui.components.voice.VoiceSession
import com.example.ui.components.voice.VoiceState
import com.example.ui.components.voice.VoiceTaskDraft
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Speak a task, review what was understood, and save it.
 *
 * Recognition and analysis live in [VoiceSession]; the editable result is a
 * [VoiceTaskDraft]. When opened from a calendar day ([initialDate]), sentences without a
 * date are scheduled on that day rather than today.
 */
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
    val scope = rememberCoroutineScope()
    val session = remember(initialDate) { VoiceSession(context, scope, initialDate) }
    DisposableEffect(session) { onDispose { session.release() } }
    var showDatePicker by remember { mutableStateOf(false) }

    val systemDialogLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            session.onSystemDialogResult(result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
        }
    }

    fun launchSystemDialog() {
        session.pauseForSystemDialog()
        try {
            systemDialogLauncher.launch(VoiceSession.recognizerIntent())
        } catch (e: ActivityNotFoundException) {
            // Devices without any speech recognizer app used to crash here.
            session.onSystemDialogUnavailable()
        }
    }

    lateinit var startListening: () -> Unit
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        session.onPermissionResult(granted)
        if (granted) startListening()
    }
    startListening = {
        when (session.start()) {
            StartOutcome.NEEDS_PERMISSION -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            StartOutcome.USE_SYSTEM_DIALOG -> launchSystemDialog()
            StartOutcome.STARTED -> Unit
        }
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        runCatching { context.startActivity(intent) }
    }

    fun close() {
        session.release()
        onDismiss()
    }

    fun deliver(draft: VoiceTaskDraft, description: String, target: (TaskEntity) -> Unit) {
        val task = draft.toTask(description, TaskCategories.getColorHex(draft.category)) ?: return
        session.transcript.takeIf { it.isNotBlank() }?.let { onVoiceCommandCaptured?.invoke(it) }
        target(task)
        close()
    }

    // Start listening as soon as the dialog opens if the permission is already granted;
    // otherwise the permission screen explains why it is needed before asking.
    LaunchedEffect(session) {
        if (session.hasPermission()) startListening()
    }

    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(0.94f).wrapContentHeight().padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VoiceDialogHeader(onClose = ::close)
                Spacer(modifier = Modifier.height(20.dp))

                when (val state = session.state) {
                    VoiceState.PermissionRequired -> PermissionRequiredContent(
                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onOpenSettings = ::openAppSettings
                    )

                    VoiceState.Idle, VoiceState.Listening, VoiceState.Processing -> VoiceListeningContent(
                        isListening = state == VoiceState.Listening,
                        isProcessing = state == VoiceState.Processing,
                        transcript = session.transcript,
                        soundLevel = session.soundLevel,
                        onMicClick = { if (state == VoiceState.Listening) session.stop() else startListening() },
                        onQuickSave = {
                            session.quickDraft()?.let { deliver(it, "ثبت سریع با گفتار", onSaveTask) }
                        },
                        onAnalyze = { session.analyze(session.transcript) },
                        onUseSystemDialog = ::launchSystemDialog
                    )

                    is VoiceState.Analyzing -> VoiceAnalyzingContent(spokenText = state.spokenText)

                    is VoiceState.Ready -> session.draft?.let { draft ->
                        VoiceDraftPreview(
                            spokenText = state.spokenText,
                            reasoning = state.reasoning,
                            draft = draft,
                            onTitleChange = { value -> session.updateDraft { it.withTitle(value) } },
                            onPickDate = { showDatePicker = true },
                            onPickTime = {
                                val (h, m) = VoiceTaskDraft.pickerStart(draft.time)
                                TimePickerDialog(context, { _, hour, minute ->
                                    session.updateDraft { it.withTime(hour, minute) }
                                }, h, m, true).show()
                            },
                            onToggleAlarm = { session.updateDraft { it.toggleAlarm() } },
                            onCyclePriority = { session.updateDraft { it.cyclePriority() } },
                            onCycleCategory = { session.updateDraft { it.cycleCategory() } },
                            onSpeakAgain = { startListening() },
                            onManualEdit = onOpenManualEdit?.let { edit -> { deliver(draft, "ثبت شده با گفتار", edit) } },
                            onSave = { deliver(draft, "ثبت شده با گفتار", onSaveTask) }
                        )
                    }

                    is VoiceState.Error -> VoiceErrorContent(
                        message = state.message,
                        isPermissionDenied = state.isPermissionDenied,
                        onRetry = { startListening() },
                        onOpenSettings = ::openAppSettings,
                        onUseSystemDialog = ::launchSystemDialog
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val draft = session.draft
        PersianDatePickerDialog(
            initialDate = draft?.dateJalali?.let(JalaliDate::parse) ?: initialDate ?: JalaliCalendar.now(),
            onDismiss = { showDatePicker = false },
            onDateSelected = { selected ->
                session.updateDraft { it.withDate(selected) }
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun VoiceDialogHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(stringResource(R.string.voice_to_task_dialog_01), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = stringResource(R.string.voice_to_task_dialog_02),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.ai_memory_dialog_15))
        }
    }
}
