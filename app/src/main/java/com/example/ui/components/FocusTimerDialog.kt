package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.util.FocusTimer
import kotlinx.coroutines.delay

/**
 * Pomodoro-style focus session for one task. The countdown follows the wall clock (see
 * [FocusTimer]) and keeps the screen on while it runs; at the end the task can be ticked off.
 */
@Composable
fun FocusTimerDialog(
    task: TaskEntity,
    onComplete: (TaskEntity) -> Unit,
    onDismiss: () -> Unit,
    clock: () -> Long = System::currentTimeMillis
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    var timer by remember { mutableStateOf(FocusTimer.ofMinutes(25)) }
    var now by remember { mutableLongStateOf(clock()) }
    var sessions by remember { mutableStateOf(0) }
    val finished = timer.isFinished(now)

    LaunchedEffect(timer.isRunning) {
        while (timer.isRunning) {
            now = clock()
            if (timer.isFinished(now)) {
                timer = timer.pause(now)
                sessions++
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                break
            }
            delay(250)
        }
    }
    // Keep the display awake only while counting down.
    LaunchedEffect(timer.isRunning) { view.keepScreenOn = timer.isRunning }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { view.keepScreenOn = false } }

    AlertDialog(
        onDismissRequest = { if (!timer.isRunning) onDismiss() },
        modifier = Modifier.testTag("focus_timer_dialog"),
        title = {
            Column {
                Text("تایمر تمرکز", fontWeight = FontWeight.Bold)
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FocusTimer.PRESETS_MIN.forEach { minutes ->
                        FilterChip(
                            selected = timer.durationMs == minutes * 60_000L,
                            enabled = !timer.isRunning,
                            onClick = { timer = FocusTimer.ofMinutes(minutes); now = clock() },
                            label = { Text(PersianText.toPersianDigits("$minutes دقیقه")) },
                            modifier = Modifier.testTag("focus_preset_$minutes")
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                    CircularProgressIndicator(
                        progress = { timer.progress(now) },
                        strokeWidth = 10.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(180.dp)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            FocusTimer.formatFa(timer.remainingMs(now)),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("focus_remaining")
                        )
                        Text(
                            when {
                                finished -> "زمان تمرکز تمام شد 🎉"
                                timer.isRunning -> "در حال تمرکز…"
                                timer.remainingMs(now) < timer.durationMs -> "متوقف شده"
                                else -> "آماده شروع"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (sessions > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        PersianText.toPersianDigits("$sessions جلسه تمرکز کامل شد"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        finished -> FilledTonalButton(
                            onClick = { timer = timer.reset(); now = clock() },
                            modifier = Modifier.testTag("focus_again")
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("جلسه بعدی")
                        }
                        timer.isRunning -> FilledTonalButton(
                            onClick = { now = clock(); timer = timer.pause(now) },
                            modifier = Modifier.testTag("focus_pause")
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("توقف")
                        }
                        else -> Button(
                            onClick = { now = clock(); timer = timer.start(now) },
                            modifier = Modifier.testTag("focus_start")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (timer.remainingMs(now) < timer.durationMs) "ادامه" else "شروع")
                        }
                    }
                    if (!task.isCompleted) {
                        TextButton(onClick = { onComplete(task) }, modifier = Modifier.testTag("focus_mark_done")) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("انجام شد")
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("focus_close")) { Text("بستن") }
        }
    )
}
