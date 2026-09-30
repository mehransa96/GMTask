package com.example.ui.screens.notes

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
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val accentColor = parseHexColor(note.tagColorHex)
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

    Card(
        shape = RoundedCornerShape(if (columnCount >= 3) 12.dp else 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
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
                    Box(
                        modifier = Modifier
                            .size(if (columnCount >= 3) 7.dp else 9.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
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

                if (columnCount < 3) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                onCopy()
                            },
                            modifier = Modifier
                                .size(24.dp)
                                .pressScaleEffect(0.9f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.secretary_advisor_tab_18),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                onDelete()
                            },
                            modifier = Modifier
                                .size(24.dp)
                                .pressScaleEffect(0.9f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.ai_memory_dialog_18),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Note Body Content
            Text(
                text = note.content,
                fontSize = bodyFontSize,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = if (columnCount >= 3) 16.sp else 19.sp,
                maxLines = maxBodyLines,
                overflow = TextOverflow.Ellipsis
            )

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
                                    border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.4f)),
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
