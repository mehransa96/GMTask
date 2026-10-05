package com.example.ui.components.voice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskPriority
import com.example.ui.theme.HighOrange
import com.example.ui.theme.LowEmerald
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.MediumAmber
import com.example.ui.theme.UrgentRed
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
internal fun VoiceAnalyzingContent(spokenText: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 20.dp)) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.voice_result_content_01),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "«$spokenText»",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Editable preview of the analysed task. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceDraftPreview(
    spokenText: String,
    reasoning: String,
    draft: VoiceTaskDraft,
    onTitleChange: (String) -> Unit,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    onToggleAlarm: () -> Unit,
    onCyclePriority: () -> Unit,
    onCycleCategory: () -> Unit,
    onSpeakAgain: () -> Unit,
    onManualEdit: (() -> Unit)?,
    onSave: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.voice_result_content_08, spokenText),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            OutlinedTextField(
                value = draft.title,
                onValueChange = onTitleChange,
                label = { Text(stringResource(R.string.voice_result_content_02)) },
                isError = draft.title.isBlank(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val date = JalaliDate.parse(draft.dateJalali)
                DraftChip(
                    text = date?.formatDetailed()?.let(PersianText::toPersianDigits) ?: draft.dateJalali,
                    onClickLabel = stringResource(R.string.voice_result_content_09),
                    onTap = onPickDate,
                    leading = { Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(12.dp)) }
                )
                DraftChip(
                    text = draft.time?.let(PersianText::toPersianDigits) ?: "بدون ساعت",
                    onClickLabel = stringResource(R.string.voice_result_content_10),
                    onTap = onPickTime,
                    leading = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(12.dp)) }
                )
                if (draft.time != null) {
                    DraftChip(
                        text = if (draft.hasAlarm) stringResource(R.string.voice_result_content_15) else stringResource(R.string.voice_result_content_16),
                        onClickLabel = stringResource(R.string.voice_result_content_11),
                        onTap = onToggleAlarm,
                        leading = {
                            Icon(
                                imageVector = if (draft.hasAlarm) Icons.Default.Alarm else Icons.Default.AlarmOff,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    )
                }
                val (priorityTitle, priorityColor) = priorityStyle(draft.priority)
                DraftChip(
                    text = priorityTitle,
                    onClickLabel = stringResource(R.string.voice_result_content_12),
                    onTap = onCyclePriority,
                    color = priorityColor
                )
                DraftChip(text = draft.category, onClickLabel = stringResource(R.string.voice_result_content_13), onTap = onCycleCategory)
            }

            if (reasoning.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = reasoning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedIconButton(onClick = onSpeakAgain, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.voice_result_content_14))
        }
        if (onManualEdit != null) {
            OutlinedButton(onClick = onManualEdit, enabled = draft.canSave, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.voice_result_content_03), fontSize = 13.sp)
            }
        }
        Button(onClick = onSave, enabled = draft.canSave, modifier = Modifier.weight(1.3f)) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.voice_result_content_04), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun DraftChip(
    text: String,
    onClickLabel: String,
    onTap: () -> Unit,
    color: Color? = null,
    leading: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = onTap,
        shape = RoundedCornerShape(8.dp),
        color = color?.copy(alpha = 0.15f) ?: MaterialTheme.colorScheme.surfaceVariant,
        border = color?.let { BorderStroke(1.dp, it.copy(alpha = 0.4f)) },
        modifier = Modifier.semantics { onClick(label = onClickLabel) { onTap(); true } }
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.let {
                it()
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = color ?: MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun priorityStyle(priority: TaskPriority): Pair<String, Color> = when (priority) {
    TaskPriority.LOW -> "اولویت: عادی" to PriorityLow
    TaskPriority.MEDIUM -> "اولویت: متوسط" to MediumAmber
    TaskPriority.HIGH -> "اولویت: مهم" to HighOrange
    TaskPriority.URGENT -> "اولویت: فوری" to UrgentRed
}

@Composable
internal fun VoiceErrorContent(
    message: String,
    isPermissionDenied: Boolean,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onUseSystemDialog: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
        Icon(Icons.Default.MicOff, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onRetry, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.voice_result_content_05))
            }
            if (isPermissionDenied) {
                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.voice_result_content_06))
                }
            } else {
                OutlinedButton(onClick = onUseSystemDialog, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.voice_result_content_07), fontSize = 12.sp)
                }
            }
        }
    }
}
