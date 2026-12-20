package com.example.ui.screens.notes

import com.example.ui.theme.surfaceDepth
import androidx.compose.ui.res.stringResource
import com.example.R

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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NoteItemCard(
    note: NoteEntity,
    columnCount: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onTagClick: (String) -> Unit,
    onTogglePin: () -> Unit = {},
    onShare: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onExportTxt: (() -> Unit)? = null,
    /** Turns the note's open checklist items (or the note itself) into tasks. */
    onConvertToTasks: (() -> Unit)? = null,
    onToggleChecklistItem: (lineIndex: Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val keepContext = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // Notes share the theme accent; per-note colours made the grid a patchwork.
    val accentColor = MaterialTheme.colorScheme.primary
    val jalaliDate = remember(note.dateJalali) { JalaliDate.parse(note.dateJalali) }
    // "۸ مهر", plus the year when it is not this year.
    val dateLabel = remember(jalaliDate, note.dateJalali) {
        jalaliDate?.let {
            val withYear = if (it.year != JalaliCalendar.now().year) " ${it.year}" else ""
            com.example.calendar.PersianText.toPersianDigits("${it.day} ${it.getMonthName()}$withYear")
        } ?: com.example.calendar.PersianText.toPersianDigits(note.dateJalali)
    }

    val dayOfWeekName = jalaliDate?.let {
        when (JalaliCalendar.getDayOfWeek(it.year, it.month, it.day)) {
            0 -> stringResource(R.string.note_item_card_01)
            1 -> stringResource(R.string.note_item_card_02)
            2 -> stringResource(R.string.note_item_card_03)
            3 -> stringResource(R.string.note_item_card_04)
            4 -> stringResource(R.string.note_item_card_05)
            5 -> stringResource(R.string.note_item_card_06)
            6 -> stringResource(R.string.note_item_card_07)
            else -> ""
        }
    } ?: ""

    val tagList = remember(note.tags) { com.example.util.Tags.parse(note.tags) }

    val cardPadding = if (columnCount >= 3) 8.dp else if (columnCount == 2) 11.dp else 14.dp
    val maxBodyLines = if (columnCount >= 3) 4 else if (columnCount == 2) 5 else 7
    val titleFontSize = if (columnCount >= 3) 12.sp else if (columnCount == 2) 13.5.sp else 15.sp
    val bodyFontSize = if (columnCount >= 3) 11.sp else if (columnCount == 2) 12.sp else 13.sp

    val style = com.example.ui.theme.AppTheme.glass
    val shape = style.panelShape(if (columnCount >= 3) 12.dp else 16.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = style.rim,
        modifier = modifier
            .fillMaxWidth()
            .surfaceDepth(style, shape)
            .pressScaleEffect(pressedScale = 0.97f)
            .clickable {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onEdit()
            }
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(cardPadding)
        ) {
            // Header Row: Subject (if present) & Action Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (note.title.isNotBlank()) {
                        Text(
                            text = note.title,
                            fontSize = titleFontSize,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        // Untitled: a muted placeholder, so the date is not shown twice.
                        Text(
                            text = "بدون عنوان",
                            fontSize = titleFontSize,
                            fontWeight = FontWeight.Medium,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                if (note.isPinned) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = "سنجاق‌شده",
                        tint = accentColor,
                        modifier = Modifier.size(14.dp).testTag("note_pinned_${note.id}")
                    )
                }
                // One menu instead of separate copy / delete icons on every card.
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(28.dp).testTag("note_menu_${note.id}")
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "گزینه‌های یادداشت", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (note.isPinned) "برداشتن سنجاق" else "سنجاق کردن") },
                            leadingIcon = { Icon(if (note.isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin, contentDescription = null) },
                            onClick = { menuOpen = false; onTogglePin() },
                            modifier = Modifier.testTag("note_pin_${note.id}")
                        )
                        DropdownMenuItem(
                            text = { Text("کپی متن") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = { menuOpen = false; onCopy() }
                        )
                        if (onConvertToTasks != null) {
                            DropdownMenuItem(
                                text = { Text("تبدیل به وظیفه") },
                                leadingIcon = { Icon(Icons.Outlined.AddTask, contentDescription = null) },
                                onClick = { menuOpen = false; onConvertToTasks() },
                                modifier = Modifier.testTag("note_to_tasks_${note.id}")
                            )
                        }
                        if (onShare != null) {
                            DropdownMenuItem(text = { Text("ارسال کپی به Google Keep") }, onClick = {
                                menuOpen = false
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND)
                                    .setType("text/plain").setPackage("com.google.android.keep")
                                    .putExtra(android.content.Intent.EXTRA_SUBJECT, note.title)
                                    .putExtra(android.content.Intent.EXTRA_TEXT, com.example.util.NoteTools.shareText(note))
                                try {
                                    keepContext.startActivity(intent)
                                } catch (_: android.content.ActivityNotFoundException) {
                                    android.widget.Toast.makeText(keepContext, "Keep نصب نیست. برنامهٔ مقصد را انتخاب کنید.", android.widget.Toast.LENGTH_LONG).show()
                                    onShare()
                                }
                            })
                            DropdownMenuItem(
                                text = { Text("اشتراک‌گذاری") },
                                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                onClick = { menuOpen = false; onShare() },
                                modifier = Modifier.testTag("note_share_${note.id}")
                            )
                        }
                        if (onExportTxt != null) {
                            DropdownMenuItem(
                                text = { Text("ذخیره به‌صورت فایل متنی") },
                                leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                                onClick = { menuOpen = false; onExportTxt() },
                                modifier = Modifier.testTag("note_export_txt_${note.id}")
                            )
                        }
                        if (onDuplicate != null) {
                            DropdownMenuItem(
                                text = { Text("تکثیر") },
                                leadingIcon = { Icon(Icons.Outlined.FileCopy, contentDescription = null) },
                                onClick = { menuOpen = false; onDuplicate() },
                                modifier = Modifier.testTag("note_duplicate_${note.id}")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onDelete() },
                            modifier = Modifier.testTag("note_delete_${note.id}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Body: the text, with checklist lines as tappable checkboxes.
            val checklist = remember(note.content) { com.example.util.NoteChecklist.items(note.content) }
            if (checklist.isEmpty()) {
                Text(
                    text = note.content,
                    fontSize = bodyFontSize,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = if (columnCount >= 3) 16.sp else 19.sp,
                    maxLines = maxBodyLines,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                val itemLines = remember(checklist) { checklist.associateBy { it.lineIndex } }
                val done = checklist.count { it.done }
                Text(
                    text = com.example.calendar.PersianText.toPersianDigits("$done از ${checklist.size} انجام شد"),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (done == checklist.size) com.example.ui.theme.AppTheme.status.success else MaterialTheme.colorScheme.primary
                )
                note.content.lines().take(maxBodyLines + 2).forEachIndexed { index, line ->
                    val item = itemLines[index]
                    if (item != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    onToggleChecklistItem(index)
                                }
                                .testTag("note_check_${note.id}_$index")
                        ) {
                            Icon(
                                imageVector = if (item.done) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = if (item.done) "انجام شده" else "انجام نشده",
                                tint = if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (columnCount >= 3) 14.dp else 18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = item.text,
                                fontSize = bodyFontSize,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textDecoration = if (item.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else if (line.isNotBlank()) {
                        Text(text = line, fontSize = bodyFontSize, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Meta Row: Date Badge & Tag Chips
            if (columnCount < 3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Date badge
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    // Tags flow
                    if (tagList.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tagList.take(if (columnCount == 2) 2 else 3).forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = accentColor.copy(alpha = 0.12f),
                                    
                                    modifier = Modifier.clickable { onTagClick(tag) }
                                ) {
                                    Text(
                                        text = "#$tag",
                                        color = accentColor,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (tagList.size > (if (columnCount == 2) 2 else 3)) {
                                Text(
                                    text = "+${tagList.size - (if (columnCount == 2) 2 else 3)}",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                // In 3 columns, display compact tag badge
                if (tagList.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = accentColor.copy(alpha = 0.12f),
                        modifier = Modifier.clickable { onTagClick(tagList.first()) }
                    ) {
                        Text(
                            text = "#${tagList.first()}",
                            color = accentColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}
