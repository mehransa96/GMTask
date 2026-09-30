package com.example.ui.screens.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.calendar.HolidayInfo
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

/** Selected day title, task count and quick actions (voice add, daily note, add task). */
@Composable
internal fun SelectedDayHeader(
    date: JalaliDate,
    isHoliday: Boolean,
    taskCount: Int,
    hasNote: Boolean,
    onVoiceAdd: () -> Unit,
    onToggleNote: () -> Unit,
    onAddTask: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = PersianText.toPersianDigits(date.formatDetailed()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isHoliday) HolidayColor else MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.selected_day_panel_05, PersianText.toPersianDigits(taskCount.toString())),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActionIcon(Icons.Default.Mic, "ثبت صوتی وظیفه برای این تاریخ", onVoiceAdd, Modifier.testTag("btn_calendar_voice_add"))
            ActionIcon(if (hasNote) Icons.Default.EditNote else Icons.Default.NoteAdd, "یادداشت روزانه", onToggleNote)
            FilledIconButton(onClick = onAddTask, modifier = Modifier.pressScaleEffect(0.92f)) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.selected_day_panel_06), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Default 40dp icon buttons (with 48dp touch targets) instead of the previous 36dp.
    FilledTonalIconButton(onClick = onClick, modifier = modifier.pressScaleEffect(0.92f)) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

/** Banner for an official holiday, or a lighter one for a regular Friday. */
@Composable
internal fun HolidayBanner(holiday: HolidayInfo?, isFriday: Boolean) {
    if (holiday == null && !isFriday) return
    Spacer(modifier = Modifier.height(6.dp))
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (holiday != null) HolidayColor.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, if (holiday != null) HolidayColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).background(HolidayColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (holiday != null) Icons.Default.Celebration else Icons.Default.Weekend,
                    contentDescription = null,
                    tint = HolidayColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (holiday != null) {
                Column {
                    Text(stringResource(R.string.selected_day_panel_01), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = HolidayColor)
                    Text(holiday.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    holiday.description?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Text(stringResource(R.string.selected_day_panel_02), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = HolidayColor)
            }
        }
    }
}

/** Inline editor for the day's note, or a tappable preview when not editing. */
@Composable
internal fun DailyNoteSection(
    isEditing: Boolean,
    draft: String,
    savedNote: String?,
    onDraftChange: (String) -> Unit,
    onStartEditing: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    AnimatedVisibility(visible = isEditing, enter = fadeIn(), exit = fadeOut()) {
        Column {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = onDraftChange,
                        placeholder = { Text(stringResource(R.string.selected_day_panel_03)) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onCancel) { Text(stringResource(R.string.ai_memory_dialog_07)) }
                        Button(onClick = onSave, modifier = Modifier.pressScaleEffect(0.95f)) { Text(stringResource(R.string.selected_day_panel_04)) }
                    }
                }
            }
        }
    }
    if (!isEditing && !savedNote.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.selected_day_panel_07), onClick = onStartEditing)
        ) {
            Text(
                text = stringResource(R.string.selected_day_panel_08, savedNote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}
