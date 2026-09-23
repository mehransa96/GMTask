package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.ui.TaskViewModel
import com.example.ui.components.CreatorTagBadge
import com.example.ui.components.EmptyNotesState
import com.example.ui.components.PersianDatePickerDialog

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
    viewModel: TaskViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allNotes by viewModel.allNotes.collectAsState()
    val noteSearchQuery by viewModel.noteSearchQuery.collectAsState()
    val noteSelectedTag by viewModel.noteSelectedTag.collectAsState()

    var showAddNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<NoteEntity?>(null) }

    // Extract all unique tags present in notes
    val allUniqueTags = remember(allNotes) {
        allNotes.flatMap { note ->
            note.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }.distinct()
    }

    val filteredNotes = remember(allNotes, noteSearchQuery, noteSelectedTag) {
        allNotes.filter { note ->
            val matchesSearch = if (noteSearchQuery.isBlank()) true else {
                note.title.contains(noteSearchQuery, ignoreCase = true) ||
                        note.content.contains(noteSearchQuery, ignoreCase = true) ||
                        note.dateJalali.contains(noteSearchQuery) ||
                        note.tags.contains(noteSearchQuery, ignoreCase = true)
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
                onClick = { showAddNoteDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_note_fab")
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
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Top Brand Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "GM",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Text(
                        text = "GMTask یادداشت‌ها",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                CreatorTagBadge()
            }

            // Header Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "دفترچه یادداشت‌ها",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "ثبت موضوع، افکار، نکات و تگ‌گذاری هوشمند",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = "${filteredNotes.size} یادداشت",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar
            OutlinedTextField(
                value = noteSearchQuery,
                onValueChange = { viewModel.setNoteSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_search_input"),
                placeholder = { Text("جستجو در عنوان، متن، تگ یا تاریخ...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "جستجو")
                },
                trailingIcon = {
                    if (noteSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setNoteSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "پاک کردن جستجو")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            // Tag Filter Chips Row (if tags exist or default categories)
            if (allUniqueTags.isNotEmpty() || noteSelectedTag != null) {
                Spacer(modifier = Modifier.height(8.dp))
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
                        onClick = { viewModel.setNoteSelectedTag(null) },
                        label = { Text("همه تگ‌ها", fontSize = 12.sp, fontWeight = if (noteSelectedTag == null) FontWeight.Bold else FontWeight.Normal) },
                        leadingIcon = {
                            Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        shape = RoundedCornerShape(10.dp)
                    )

                    allUniqueTags.forEach { tag ->
                        val isSelected = noteSelectedTag == tag
                        val noteWithTag = allNotes.firstOrNull { it.tags.contains(tag) }
                        val tagColor = noteWithTag?.let { parseHexColor(it.tagColorHex) } ?: MaterialTheme.colorScheme.primary

                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                viewModel.setNoteSelectedTag(if (isSelected) null else tag)
                            },
                            label = {
                                Text(
                                    text = "#$tag",
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(tagColor)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyNotesState(
                        title = if (noteSearchQuery.isBlank() && noteSelectedTag == null) "هنوز یادداشتی ثبت نشده است" else "یادداشتی با این فیلتر یافت نشد",
                        subtitle = if (noteSearchQuery.isBlank() && noteSelectedTag == null)
                            "با زدن دکمه زیر، یادداشتی با موضوع، متن و تگ دلخواه ایجاد کنید"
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
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    items(filteredNotes, key = { it.id }) { note ->
                        NoteItemCard(
                            note = note,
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
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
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

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onEdit,
                onLongClick = onCopy
            )
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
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
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (note.title.isNotBlank()) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = if (jalaliDate != null) "$dayOfWeekName، ${jalaliDate.day} ${jalaliDate.getMonthName()}" else note.dateJalali,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "کپی",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "ویرایش",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "حذف",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Note Body Content
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 22.sp,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Meta Row: Date Badge & Tag Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Date badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Event,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (jalaliDate != null) "${jalaliDate.day} ${jalaliDate.getMonthName()} ${jalaliDate.year}" else note.dateJalali,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }

                // Tags flow
                if (tagList.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tagList.take(3).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accentColor.copy(alpha = 0.12f),
                                border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.4f)),
                                modifier = Modifier.clickable { onTagClick(tag) }
                            ) {
                                Text(
                                    text = "#$tag",
                                    color = accentColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (tagList.size > 3) {
                            Text(
                                text = "+${tagList.size - 3}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                    modifier = Modifier.fillMaxWidth()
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
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تاریخ: ${selectedDate.formatDetailed()}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "تغییر",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Tags Input Field
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("تگ‌ها و دسته‌بندی‌ها") },
                    placeholder = { Text("تگ‌ها با ویرگول (مثلاً: کاری، ایده، مهم)") },
                    leadingIcon = {
                        Icon(Icons.Default.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Preset Tag Suggestions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PRESET_TAG_SUGGESTIONS.forEach { presetTag ->
                        SuggestionChip(
                            onClick = {
                                val currentTagsList = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                                if (!currentTagsList.contains(presetTag)) {
                                    currentTagsList.add(presetTag)
                                    tags = currentTagsList.joinToString(", ")
                                }
                            },
                            label = { Text("+$presetTag", fontSize = 11.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                // Color Palette Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "رنگ اختصاصی یادداشت و تگ:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NOTE_PRESET_COLORS.forEach { hex ->
                            val color = parseHexColor(hex)
                            val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable { selectedColorHex = hex }
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Content Text Field
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("متن کامل یادداشت") },
                    placeholder = { Text("یادداشت خود را اینجا بنویسید...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 110.dp, max = 180.dp)
                        .testTag("note_content_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isNotBlank() || title.isNotBlank()) {
                        onSave(selectedDate, title.trim(), content.trim(), tags.trim(), selectedColorHex)
                    }
                },
                enabled = content.isNotBlank() || title.isNotBlank(),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("ذخیره")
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
            onDateSelected = {
                selectedDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
