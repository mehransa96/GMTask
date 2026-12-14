package com.example.ui.screens

import com.example.calendar.PersianText

import com.example.ui.screens.notes.NoteEditorDialog
import com.example.ui.screens.notes.NoteItemCard
import com.example.ui.screens.notes.NoteReaderDialog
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.automirrored.filled.Sort
import com.example.util.NoteList
import com.example.util.NoteTools
import com.example.util.NoteSortOrder
import kotlinx.coroutines.launch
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
import com.example.ui.components.TagFilterRow
import com.example.ui.components.EmptyNotesState
import com.example.ui.components.PersianDatePickerDialog
import com.example.ui.util.*
import androidx.compose.ui.res.stringResource
import com.example.R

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
    val saveTextFile = rememberTextFileSaver()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val allNotes by viewModel.allNotes.collectAsState()
    val noteSearchQuery by viewModel.noteSearchQuery.collectAsState()
    val noteSelectedTag by viewModel.noteSelectedTag.collectAsState()
    val noteColumnCount by viewModel.noteColumnCount.collectAsState()
    val noteSortOrder by viewModel.noteSortOrder.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun convertToTasks(note: NoteEntity) {
        viewModel.convertToTasks(note) { count ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    if (count == 0) "موردی برای تبدیل به وظیفه پیدا نشد"
                    else PersianText.toPersianDigits("$count وظیفه برای ${JalaliDate.parse(note.dateJalali)?.formatDetailed() ?: note.dateJalali} ساخته شد")
                )
            }
        }
    }
    var readingNoteId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Deleting asks nothing; the snackbar brings the note back.
    fun deleteWithUndo(note: NoteEntity) {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        viewModel.deleteNote(note)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "یادداشت «${note.title.ifBlank { note.content.take(20) }}» حذف شد",
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreNote(note)
        }
    }

    var showAddNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }

    val importKeep = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val draft = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openInputStream(uri)).use {
                        com.example.googlesync.KeepTransfer.draft(it)
                    }
                }
                if (editingNote == null && !showAddNoteDialog) editingNote = draft
            } catch (_: Exception) {
                snackbarHostState.showSnackbar("فایل JSON یک یادداشت متنی یا فهرست Keep را انتخاب کنید.")
            }
        }
    }

    // Every tag in use with its count, most used first (lenient parsing, letter-variant aware).
    val tagCounts = remember(allNotes) { com.example.util.Tags.counts(allNotes.map { it.tags }) }

    val filteredNotes = remember(allNotes, noteSearchQuery, noteSelectedTag, noteSortOrder) {
        NoteList.build(allNotes, noteSearchQuery, noteSelectedTag, noteSortOrder)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
            // Header: title with the count, sort order and layout.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notes_view_01),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = com.example.calendar.PersianText.toPersianDigits("${allNotes.size} یادداشت") +
                            (allNotes.count { it.isPinned }.takeIf { it > 0 }?.let { "، " + com.example.calendar.PersianText.toPersianDigits("$it سنجاق‌شده") } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                var sortMenuOpen by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { sortMenuOpen = true }, modifier = Modifier.testTag("btn_note_sort")) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "مرتب‌سازی: ${noteSortOrder.titleFa}")
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        NoteSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.titleFa) },
                                trailingIcon = if (order == noteSortOrder) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = { sortMenuOpen = false; viewModel.setNoteSortOrder(order) },
                                modifier = Modifier.testTag("note_sort_${order.name.lowercase()}")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("ورود متن یا فهرست Keep از Takeout (JSON)") },
                            onClick = {
                                sortMenuOpen = false
                                importKeep.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            }
                        )
                        if (allNotes.isNotEmpty()) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(PersianText.toPersianDigits("خروجی همه یادداشت‌ها (${allNotes.size})")) },
                                leadingIcon = { Icon(Icons.Default.IosShare, contentDescription = null) },
                                onClick = {
                                    sortMenuOpen = false
                                    context.shareText(NoteTools.exportAll(allNotes), "خروجی یادداشت‌ها")
                                },
                                modifier = Modifier.testTag("notes_export_all")
                            )
                            DropdownMenuItem(
                                text = { Text(PersianText.toPersianDigits("ذخیره همه در فایل متنی (${allNotes.size})")) },
                                leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                                onClick = {
                                    sortMenuOpen = false
                                    saveTextFile(NoteTools.exportAllFileName(JalaliCalendar.now()), NoteTools.exportAll(allNotes))
                                },
                                modifier = Modifier.testTag("notes_export_all_txt")
                            )
                        }
                    }
                }
                // One button cycles 1 → 2 → 3 columns (it showed three buttons before).
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        viewModel.setNoteColumnCount(noteColumnCount % 3 + 1)
                    },
                    modifier = Modifier.testTag("btn_notes_columns")
                ) {
                    Icon(
                        imageVector = when (noteColumnCount) { 1 -> Icons.Default.ViewAgenda; 2 -> Icons.Default.GridView; else -> Icons.Default.ViewCompact },
                        contentDescription = when (noteColumnCount) {
                            1 -> stringResource(R.string.notes_view_06)
                            2 -> stringResource(R.string.notes_view_07)
                            else -> stringResource(R.string.notes_view_08)
                        }
                    )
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

            // Tag filter: only tags that notes actually carry, with counts.
            Spacer(modifier = Modifier.height(6.dp))
            TagFilterRow(
                tags = tagCounts,
                selected = noteSelectedTag,
                onSelect = { tag ->
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    viewModel.setNoteSelectedTag(tag)
                },
                testTagPrefix = "note_tag"
            )

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = filteredNotes.isEmpty() to noteColumnCount,
                transitionSpec = { com.example.ui.util.fadeThrough() },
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
                                modifier = smoothItem(),
                                // A tap opens the note to read; editing is one tap further.
                                onEdit = { readingNoteId = note.id },
                                onDelete = { deleteWithUndo(note) },
                                onTogglePin = { viewModel.togglePinned(note) },
                                onToggleChecklistItem = { line -> viewModel.toggleChecklistItem(note, line) },
                                onTagClick = { clickedTag ->
                                    viewModel.setNoteSelectedTag(clickedTag)
                                },
                                onShare = { context.shareText(NoteTools.shareText(note), "اشتراک‌گذاری یادداشت") },
                                onDuplicate = { viewModel.duplicateNote(note) },
                                onExportTxt = { saveTextFile(NoteTools.fileName(note), NoteTools.shareText(note)) },
                                onConvertToTasks = { convertToTasks(note) },
                                onCopy = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val fullText = NoteTools.shareText(note)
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

    // Reading view; it follows the stored note, so ticks and pins show at once.
    readingNoteId?.let { id ->
        val note = allNotes.firstOrNull { it.id == id }
        if (note == null) {
            LaunchedEffect(id) { readingNoteId = null }
        } else {
            NoteReaderDialog(
                note = note,
                onDismiss = { readingNoteId = null },
                onEdit = { readingNoteId = null; editingNote = note },
                onShare = { context.shareText(NoteTools.shareText(note), "اشتراک‌گذاری یادداشت") },
                onExportTxt = { saveTextFile(NoteTools.fileName(note), NoteTools.shareText(note)) },
                onTogglePin = { viewModel.togglePinned(note) },
                onConvertToTasks = { convertToTasks(note) },
                onToggleChecklistItem = { line -> viewModel.toggleChecklistItem(note, line) }
            )
        }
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
            dialogTitle = if (note.id == 0L) "بررسی یادداشت Keep" else "ویرایش یادداشت",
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
}
