package com.example.ui.screens.notes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.ui.NotesViewModel
import com.example.ui.components.CreatorTagBadge
import com.example.ui.components.EmptyNotesState
import com.example.ui.components.PersianDatePickerDialog
import com.example.ui.util.*
import com.example.ui.screens.*
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
internal fun NoteEditorDialog(
    initialDate: JalaliDate,
    initialTitle: String,
    initialContent: String,
    initialTags: String,
    initialColorHex: String,
    dialogTitle: String,
    onSave: (JalaliDate, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var selectedDate by remember { mutableStateOf(initialDate) }
    var title by remember { mutableStateOf(initialTitle) }
    var content by remember { mutableStateOf(initialContent) }
    var tags by remember { mutableStateOf(initialTags) }
    var selectedColorHex by remember { mutableStateOf(initialColorHex) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = dialogTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header / Subject Field
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.note_editor_dialog_01)) },
                    placeholder = { Text(stringResource(R.string.note_editor_dialog_02)) },
                    leadingIcon = {
                        Icon(Icons.Default.Title, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input")
                )

                // Date Selector
                OutlinedCard(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(stringResource(R.string.note_editor_dialog_03), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = com.example.calendar.PersianText.toPersianDigits("${selectedDate.day} ${selectedDate.getMonthName()} ${selectedDate.year}"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Text(stringResource(R.string.note_editor_dialog_04), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Templates, offered while the note is still empty.
                if (content.isBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Article, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("قالب:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        com.example.util.NoteTools.TEMPLATES.forEach { template ->
                            AssistChip(
                                onClick = {
                                    content = template.content
                                    if (title.isBlank()) title = template.noteTitle
                                    tags = com.example.util.Tags.format(com.example.util.Tags.parse(tags) + com.example.util.Tags.parse(template.tags))
                                },
                                label = { Text(template.titleFa, fontSize = 12.sp) },
                                modifier = Modifier.testTag("note_template_${template.key}")
                            )
                        }
                    }
                }

                // Note Content Field
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.note_editor_dialog_05)) },
                    placeholder = { Text(stringResource(R.string.note_editor_dialog_06)) },
                    minLines = 4,
                    maxLines = 8,
                    supportingText = if (content.isNotBlank()) {
                        {
                            val (words, chars) = remember(content) { com.example.util.NoteTools.counts(content) }
                            Text(
                                com.example.calendar.PersianText.toPersianDigits("$words کلمه · $chars نویسه"),
                                modifier = Modifier.testTag("note_word_count")
                            )
                        }
                    } else null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_content_input")
                )
                TextButton(
                    onClick = { content = com.example.util.NoteChecklist.appendItem(content) },
                    modifier = Modifier.testTag("btn_note_add_checklist")
                ) {
                    Icon(Icons.Outlined.CheckBox, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("افزودن مورد چک‌لیست", fontSize = 12.sp)
                }

                // Tags Field
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text(stringResource(R.string.note_editor_dialog_07)) },
                    placeholder = { Text(stringResource(R.string.note_editor_dialog_08)) },
                    leadingIcon = {
                        Icon(Icons.Default.Label, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_tags_input")
                )

                // Preset Tag Suggestions Clickable
                Text(
                    text = stringResource(R.string.note_editor_dialog_09),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PRESET_TAG_SUGGESTIONS.forEach { sug ->
                        SuggestionChip(
                            onClick = {
                                val currentList = com.example.util.Tags.parse(tags)
                                if (!currentList.contains(sug)) {
                                    tags = if (tags.isBlank()) sug else "$tags, $sug"
                                }
                            },
                            label = { Text("#$sug", fontSize = 11.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                // Tag Color Accent Picker
                Text(
                    text = stringResource(R.string.note_editor_dialog_10),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NOTE_PRESET_COLORS.forEach { hex ->
                        val color = parseHexColor(hex)
                        val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    selectedColorHex = hex
                                }
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onSave(selectedDate, title.trim(), content.trim(), com.example.util.Tags.format(com.example.util.Tags.parse(tags)), selectedColorHex)
                    }
                },
                enabled = content.isNotBlank(),
                modifier = Modifier
                    .pressScaleEffect(0.95f)
                    .testTag("save_note_button")
            ) {
                Text(stringResource(R.string.selected_day_panel_04))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.add_task_bottom_sheet_18))
            }
        }
    )

    if (showDatePicker) {
        PersianDatePickerDialog(
            initialDate = selectedDate,
            onDateSelected = { newDate ->
                selectedDate = newDate
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
