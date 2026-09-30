package com.example.ui.screens

import com.example.calendar.PersianText

import com.example.ui.screens.notes.NoteEditorDialog
import com.example.ui.screens.notes.NoteItemCard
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
import androidx.compose.ui.res.stringResource
import com.example.R

val NOTE_PRESET_COLORS = listOf(
    "#3B82F6", // Blue
    "#10B981", // Emerald
    "#8B5CF6", // Purple
    "#F59E0B", // Amber
    "#EF4444", // Red
    "#EC4899", // Pink
    "#06B6D4", // Cyan
    "#14B8A6"  // Teal
)

val PRESET_TAG_SUGGESTIONS = listOf(
    "کاری",
    "ایده",
    "پروژه",
    "شخصی",
    "مالی",
    "مهم",
    "جلسه",
    "یادگیری"
)

fun parseHexColor(hex: String, fallback: Color = Color(0xFF3B82F6)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val colorLong = clean.toLong(16)
        if (clean.length == 6) {
            Color(colorLong or 0x00000000FF000000)
        } else {
            Color(colorLong)
        }
    } catch (e: Exception) {
        fallback
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesView(
    viewModel: NotesViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val allNotes by viewModel.allNotes.collectAsState()
    val noteSearchQuery by viewModel.noteSearchQuery.collectAsState()
    val noteSelectedTag by viewModel.noteSelectedTag.collectAsState()
    val noteColumnCount by viewModel.noteColumnCount.collectAsState()

    var showAddNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<NoteEntity?>(null) }

    // Extract all unique tags present in notes with count
    val tagCounts = remember(allNotes) {
        val counts = mutableMapOf<String, Int>()
        allNotes.forEach { note ->
            note.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        counts
    }

    val allUniqueTags = remember(tagCounts) {
        tagCounts.keys.toList().sorted()
    }

    val filteredNotes = remember(allNotes, noteSearchQuery, noteSelectedTag) {
        allNotes.filter { note ->
            val matchesSearch = if (noteSearchQuery.isBlank()) true else {
                com.example.calendar.PersianText.matchesSearch(note.title, noteSearchQuery) ||
                        com.example.calendar.PersianText.matchesSearch(note.content, noteSearchQuery) ||
                        com.example.calendar.PersianText.matchesSearch(note.dateJalali, noteSearchQuery) ||
                        com.example.calendar.PersianText.matchesSearch(note.tags, noteSearchQuery)
            }
            val matchesTag = if (noteSelectedTag.isNullOrBlank()) true else {
                note.tags.split(",").map { it.trim() }.contains(noteSelectedTag)
            }
            matchesSearch && matchesTag
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    showAddNoteDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .pressScaleEffect(pressedScale = 0.92f)
                    .testTag("add_note_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.notes_view_05))
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            // Top Brand Header Row with Column Layout Toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "GM",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.notes_view_01),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Created by Mehran Sabzali",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // 1-Col / 2-Col / 3-Col Toggle Group
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("note_column_toggle_group")
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // 1 Column
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (noteColumnCount == 1) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .size(30.dp)
                                .pressScaleEffect(0.92f)
                                .clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    viewModel.setNoteColumnCount(1)
                                }
                                .testTag("btn_notes_1_col")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ViewAgenda,
                                    contentDescription = stringResource(R.string.notes_view_06),
                                    tint = if (noteColumnCount == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // 2 Columns
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (noteColumnCount == 2) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .size(30.dp)
                                .pressScaleEffect(0.92f)
                                .clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    viewModel.setNoteColumnCount(2)
                                }
                                .testTag("btn_notes_2_col")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.GridView,
                                    contentDescription = stringResource(R.string.notes_view_07),
                                    tint = if (noteColumnCount == 2) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // 3 Columns
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (noteColumnCount == 3) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .size(30.dp)
                                .pressScaleEffect(0.92f)
                                .clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    viewModel.setNoteColumnCount(3)
                                }
                                .testTag("btn_notes_3_col")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ViewCompact,
                                    contentDescription = stringResource(R.string.notes_view_08),
                                    tint = if (noteColumnCount == 3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar
            OutlinedTextField(
                value = noteSearchQuery,
                onValueChange = { viewModel.setNoteSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_search_input"),
                placeholder = { Text(stringResource(R.string.notes_view_02), fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.notes_view_09), modifier = Modifier.size(20.dp))
                },
                trailingIcon = {
                    if (noteSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setNoteSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.notes_view_10), modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            )

            // Tag Filter Chips Bar with Live Tag Counts & Quick Filtering
            val displayTags = remember(allUniqueTags) {
                if (allUniqueTags.isNotEmpty()) allUniqueTags else PRESET_TAG_SUGGESTIONS
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // "All Tags" chip
                FilterChip(
                    selected = noteSelectedTag == null,
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        viewModel.setNoteSelectedTag(null)
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.notes_view_11, PersianText.toPersianDigits(allNotes.size.toString())),
                            fontSize = 11.5.sp,
                            fontWeight = if (noteSelectedTag == null) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(13.dp))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .pressScaleEffect(pressedScale = 0.95f)
                        .testTag("note_tag_all")
                )

                displayTags.forEach { tag ->
                    val isSelected = noteSelectedTag == tag
                    val count = tagCounts[tag] ?: 0
                    val noteWithTag = allNotes.firstOrNull { it.tags.contains(tag) }
                    val tagColor = noteWithTag?.let { parseHexColor(it.tagColorHex) } ?: MaterialTheme.colorScheme.primary

                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            viewModel.setNoteSelectedTag(if (isSelected) null else tag)
                        },
                        label = {
                            Text(
                                text = if (count > 0) "#$tag ($count)" else "#$tag",
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(tagColor)
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .pressScaleEffect(pressedScale = 0.95f)
                            .testTag("note_tag_$tag")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = filteredNotes.isEmpty() to noteColumnCount,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(220, easing = MotionPhysics.EmphasizedDecelerate)) +
                     scaleIn(initialScale = 0.98f, animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f)))
                        .togetherWith(
                            fadeOut(animationSpec = tween(140, easing = MotionPhysics.EmphasizedAccelerate))
                        )
                },
                label = "notesContentAnimatedContent",
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) { (isEmpty, colCount) ->
                if (isEmpty) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyNotesState(
                            title = if (noteSearchQuery.isBlank() && noteSelectedTag == null) stringResource(R.string.notes_view_12) else stringResource(R.string.notes_view_13),
                            subtitle = if (noteSearchQuery.isBlank() && noteSelectedTag == null)
                                stringResource(R.string.notes_view_14)
                            else
                                stringResource(R.string.notes_view_15),
                            actionText = if (noteSearchQuery.isBlank() && noteSelectedTag == null) stringResource(R.string.notes_view_16) else stringResource(R.string.notes_view_17),
                            onActionClick = if (noteSearchQuery.isBlank() && noteSelectedTag == null) {
                                {
                                    editingNote = null
                                    showAddNoteDialog = true
                                }
                            } else {
                                {
                                    viewModel.setNoteSearchQuery("")
                                    viewModel.setNoteSelectedTag(null)
                                }
                            }
                        )
                    }
                } else {
                    // Adaptive 1, 2, or 3 column Layout
                    val columns = GridCells.Fixed(colCount.coerceIn(1, 3))
                    val spacing = if (colCount >= 3) 6.dp else 8.dp

                    LazyVerticalGrid(
                        columns = columns,
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalArrangement = Arrangement.spacedBy(spacing),
                        contentPadding = PaddingValues(bottom = 96.dp), // clear of the add button
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("notes_grid_${colCount}_col")
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            NoteItemCard(
                                note = note,
                                columnCount = colCount,
                                modifier = Modifier.animateItem(),
                                onEdit = { editingNote = note },
                                onDelete = { noteToDelete = note },
                                onTagClick = { clickedTag ->
                                    viewModel.setNoteSelectedTag(clickedTag)
                                },
                                onCopy = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val fullText = buildString {
                                        if (note.title.isNotBlank()) appendLine("📌 ${note.title}")
                                        appendLine("📅 تاریخ: ${note.dateJalali}")
                                        if (note.tags.isNotBlank()) appendLine("🏷️ تگ‌ها: ${note.tags}")
                                        appendLine()
                                        append(note.content)
                                    }
                                    val clip = ClipData.newPlainText(context.getString(R.string.notes_view_03), fullText)
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "یادداشت در کلیپ‌بورد کپی شد", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Add Note Dialog
    if (showAddNoteDialog) {
        NoteEditorDialog(
            initialDate = JalaliCalendar.now(),
            initialTitle = "",
            initialContent = "",
            initialTags = "",
            initialColorHex = "#3B82F6",
            dialogTitle = "ثبت یادداشت جدید با موضوع و تگ",
            onSave = { date, title, content, tags, colorHex ->
                viewModel.saveNote(
                    NoteEntity(
                        dateJalali = date.formatNumeric(false),
                        title = title,
                        content = content,
                        tags = tags,
                        tagColorHex = colorHex
                    )
                )
                showAddNoteDialog = false
            },
            onDismiss = { showAddNoteDialog = false }
        )
    }

    // Edit Note Dialog
    editingNote?.let { note ->
        val parts = note.dateJalali.split("/")
        val initialDate = if (parts.size == 3) {
            JalaliDate(
                parts[0].toIntOrNull() ?: JalaliCalendar.now().year,
                parts[1].toIntOrNull() ?: JalaliCalendar.now().month,
                parts[2].toIntOrNull() ?: JalaliCalendar.now().day
            )
        } else {
            JalaliCalendar.now()
        }

        NoteEditorDialog(
            initialDate = initialDate,
            initialTitle = note.title,
            initialContent = note.content,
            initialTags = note.tags,
            initialColorHex = note.tagColorHex.ifBlank { "#3B82F6" },
            dialogTitle = "ویرایش یادداشت",
            onSave = { date, title, content, tags, colorHex ->
                viewModel.saveNote(
                    note.copy(
                        dateJalali = date.formatNumeric(false),
                        title = title,
                        content = content,
                        tags = tags,
                        tagColorHex = colorHex
                    )
                )
                editingNote = null
            },
            onDismiss = { editingNote = null }
        )
    }

    // Delete Confirmation Dialog
    noteToDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            title = { Text(stringResource(R.string.notes_view_04), fontWeight = FontWeight.Bold) },
            text = { Text("آیا از حذف یادداشت «${note.title.ifBlank { note.content.take(25) }}» اطمینان دارید؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        viewModel.deleteNote(note)
                        noteToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.task_edit_dialog_10))
                }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) {
                    Text(stringResource(R.string.add_task_bottom_sheet_18))
                }
            }
        )
    }
}
