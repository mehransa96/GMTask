package com.example.ui.screens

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
                Icon(Icons.Default.Add, contentDescription = "افزودن یادداشت جدید")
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
                            text = "GMTask یادداشت‌ها",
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
                                    contentDescription = "تک ستونه",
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
                                    contentDescription = "دو ستونه",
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
                                    contentDescription = "سه ستونه",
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
                placeholder = { Text("جستجو در عنوان، متن، تگ یا تاریخ...", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "جستجو", modifier = Modifier.size(20.dp))
                },
                trailingIcon = {
                    if (noteSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setNoteSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "پاک کردن جستجو", modifier = Modifier.size(18.dp))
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
                            text = "همه (${allNotes.size})",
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
                            title = if (noteSearchQuery.isBlank() && noteSelectedTag == null) "هنوز یادداشتی ثبت نشده است" else "یادداشتی با این فیلتر یافت نشد",
                            subtitle = if (noteSearchQuery.isBlank() && noteSelectedTag == null)
                                "با زدن دکمه + یادداشتی با موضوع، متن و تگ دلخواه ایجاد کنید"
                            else
                                "فیلتر یا جستجوی خود را پاک کنید تا همه یادداشت‌ها را ببینید",
                            actionText = if (noteSearchQuery.isBlank() && noteSelectedTag == null) "ایجاد یادداشت جدید" else "پاک کردن فیلترها",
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
                                    val clip = ClipData.newPlainText("یادداشت GMTask", fullText)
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
            title = { Text("حذف یادداشت", fontWeight = FontWeight.Bold) },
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
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteItemCard(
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
    val dateParts = note.dateJalali.split("/")
    val jalaliDate = if (dateParts.size == 3) {
        JalaliDate(
            dateParts[0].toIntOrNull() ?: 1405,
            dateParts[1].toIntOrNull() ?: 1,
            dateParts[2].toIntOrNull() ?: 1
        )
    } else {
        null
    }

    val dayOfWeekName = jalaliDate?.let {
        when (JalaliCalendar.getDayOfWeek(it.year, it.month, it.day)) {
            0 -> "شنبه"
            1 -> "یکشنبه"
            2 -> "دوشنبه"
            3 -> "سه‌شنبه"
            4 -> "چهارشنبه"
            5 -> "پنج‌شنبه"
            6 -> "جمعه"
            else -> ""
        }
    } ?: ""

    val tagList = remember(note.tags) {
        note.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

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
                        Text(
                            text = if (jalaliDate != null) "${jalaliDate.day} ${jalaliDate.getMonthName()}" else note.dateJalali,
                            fontSize = titleFontSize,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                contentDescription = "کپی",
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
                                contentDescription = "حذف",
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
                            text = if (jalaliDate != null) "${jalaliDate.day} ${jalaliDate.getMonthName()}" else note.dateJalali,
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

@Composable
private fun NoteEditorDialog(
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
                    label = { Text("موضوع یا سربرگ (Subject)") },
                    placeholder = { Text("مثال: نکات جلسه استراتژی، ایده کمپین...") },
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
                                Text("تاریخ یادداشت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${selectedDate.day} ${selectedDate.getMonthName()} ${selectedDate.year}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Text("تغییر", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Note Content Field
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("متن یادداشت *") },
                    placeholder = { Text("افکار، تصمیمات یا نکات مهم خود را اینجا یادداشت کنید...") },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_content_input")
                )

                // Tags Field
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("تگ‌ها (با کاما جدا کنید)") },
                    placeholder = { Text("مثال: کاری, ایده, پروژه") },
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
                    text = "پیشنهاد تگ‌های پرکاربرد:",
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
                                val currentList = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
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
                    text = "رنگ نشانگر یادداشت:",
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
                        onSave(selectedDate, title.trim(), content.trim(), tags.trim(), selectedColorHex)
                    }
                },
                enabled = content.isNotBlank(),
                modifier = Modifier
                    .pressScaleEffect(0.95f)
                    .testTag("save_note_button")
            ) {
                Text("ذخیره یادداشت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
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
