package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.NoteEntity
import com.example.ui.TaskViewModel
import com.example.ui.util.rememberAppHaptic

// 7 Modern pastel & rich color schemes for notes
val NoteColorPalette = listOf(
    Color(0xFFF9FAFB) to Color(0xFF1F2937), // 0: Clean Slate / Soft Neutral
    Color(0xFFFEF3C7) to Color(0xFF78350F), // 1: Warm Amber / Sunflower
    Color(0xFFDCFCE7) to Color(0xFF14532D), // 2: Mint Green / Emerald
    Color(0xFFE0E7FF) to Color(0xFF312E81), // 3: Soft Indigo / Sky Blue
    Color(0xFFFCE7F3) to Color(0xFF831843), // 4: Rose Pink / Blush
    Color(0xFFF3E8FF) to Color(0xFF581C87), // 5: Lavender / Violet
    Color(0xFFFFEDD5) to Color(0xFF7C2D12)  // 6: Coral / Peach
)

val NoteColorPaletteDark = listOf(
    Color(0xFF262A30) to Color(0xFFE2E8F0), // 0: Dark Charcoal
    Color(0xFF453011) to Color(0xFFFDE68A), // 1: Dark Amber
    Color(0xFF143823) to Color(0xFFBBF7D0), // 2: Dark Mint
    Color(0xFF1E293B) to Color(0xFFC7D2FE), // 3: Dark Indigo
    Color(0xFF3B182B) to Color(0xFFFBCFE8), // 4: Dark Rose
    Color(0xFF2E1B4E) to Color(0xFFE9D5FF), // 5: Dark Lavender
    Color(0xFF3E2015) to Color(0xFFFED7AA)  // 6: Dark Coral
)

val NoteCategories = listOf("همه", "کاری", "شخصی", "ایده", "تحصیلی", "خرید", "مهم")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotesView(
    viewModel: TaskViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberAppHaptic()

    val filteredNotes by viewModel.filteredNotes.collectAsState()
    val allNotes by viewModel.allNotes.collectAsState()
    val searchQuery by viewModel.noteSearchQuery.collectAsState()
    val selectedCategory by viewModel.noteCategoryFilter.collectAsState()

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<NoteEntity?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            modifier = modifier
                .fillMaxSize()
                .testTag("notes_screen"),
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        haptic.onTaskCompleted()
                        editingNote = null
                        showEditorSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_note_fab")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "افزودن یادداشت جدید"
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "یادداشت جدید",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            ) {
                // Top Header Section with Count Badge
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 12.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "یادداشت‌ها",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${JalaliCalendar.toPersianDigits(allNotes.size.toString())} یادداشت",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "ثبت سریع یادداشت با ویرایشگر مارک‌داون و پشتیبانی از رنگ‌بندی و همگام‌سازی",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Dedicated Search Bar for Filtering Notes
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setNoteSearchQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("notes_search_input"),
                    placeholder = { Text("جستجو در یادداشت‌ها، محتوا و برچسب‌ها...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "جستجو",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setNoteSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "پاک کردن متن"
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                )

                // Category Filter Chips
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(NoteCategories) { cat ->
                        val isSelected = if (cat == "همه") {
                            selectedCategory == null || selectedCategory == "همه"
                        } else {
                            selectedCategory == cat
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    haptic.onLightTick()
                                    viewModel.setNoteCategoryFilter(if (cat == "همه") null else cat)
                                }
                                .testTag("note_cat_chip_$cat")
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // List View for Displaying Existing Entries
                if (filteredNotes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 70.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.size(80.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(38.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (searchQuery.isNotEmpty() || selectedCategory != null)
                                    "هیچ یادداشتی مطابق با جستجو پیدا نشد"
                                else
                                    "هنوز یادداشتی ثبت نکرده‌اید",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "یادداشت‌ها، متون مارک‌داون، لیست‌ها و ایده‌های خود را به سادگی یادداشت کنید.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            TextButton(
                                onClick = {
                                    haptic.onTaskCompleted()
                                    editingNote = null
                                    showEditorSheet = true
                                },
                                modifier = Modifier.testTag("create_first_note_btn")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ایجاد یادداشت جدید", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    val pinnedNotes = filteredNotes.filter { it.isPinned }
                    val otherNotes = filteredNotes.filter { !it.isPinned }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("notes_lazy_column"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 104.dp, top = 6.dp)
                    ) {
                        if (pinnedNotes.isNotEmpty()) {
                            item(key = "pinned_header") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "سنجاق شده (${JalaliCalendar.toPersianDigits(pinnedNotes.size.toString())})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            items(pinnedNotes, key = { "pinned_${it.id}" }) { note ->
                                NoteCardItem(
                                    note = note,
                                    onEdit = {
                                        haptic.onLightTick()
                                        editingNote = note
                                        showEditorSheet = true
                                    },
                                    onTogglePin = {
                                        haptic.onLightTick()
                                        viewModel.toggleNotePin(note)
                                    },
                                    onDelete = {
                                        noteToDelete = note
                                    },
                                    onColorChange = { colorIdx ->
                                        viewModel.updateNoteColor(note, colorIdx)
                                    }
                                )
                            }
                        }

                        if (otherNotes.isNotEmpty()) {
                            if (pinnedNotes.isNotEmpty()) {
                                item(key = "other_header") {
                                    Text(
                                        text = "همه یادداشت‌ها (${JalaliCalendar.toPersianDigits(otherNotes.size.toString())})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                    )
                                }
                            }

                            items(otherNotes, key = { "note_${it.id}" }) { note ->
                                NoteCardItem(
                                    note = note,
                                    onEdit = {
                                        haptic.onLightTick()
                                        editingNote = note
                                        showEditorSheet = true
                                    },
                                    onTogglePin = {
                                        haptic.onLightTick()
                                        viewModel.toggleNotePin(note)
                                    },
                                    onDelete = {
                                        noteToDelete = note
                                    },
                                    onColorChange = { colorIdx ->
                                        viewModel.updateNoteColor(note, colorIdx)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Delete Confirmation Dialog
        noteToDelete?.let { note ->
            AlertDialog(
                onDismissRequest = { noteToDelete = null },
                title = {
                    Text(
                        text = "حذف یادداشت",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                text = {
                    Text(
                        text = "آیا از حذف یادداشت «${note.title.ifEmpty { "بدون عنوان" }}» اطمینان دارید؟"
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            haptic.onTaskCompleted()
                            viewModel.deleteNote(note)
                            noteToDelete = null
                        }
                    ) {
                        Text("حذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { noteToDelete = null }) {
                        Text("انصراف")
                    }
                }
            )
        }

        // Add / Edit Note Modal with Markdown Support
        if (showEditorSheet) {
            NoteMarkdownEditorModal(
                note = editingNote,
                onDismiss = { showEditorSheet = false },
                onSave = { title, content, category, colorIndex, isPinned, tags ->
                    viewModel.saveNote(
                        id = editingNote?.id ?: 0L,
                        title = title,
                        content = content,
                        category = category,
                        colorIndex = colorIndex,
                        isPinned = isPinned,
                        tags = tags
                    )
                    showEditorSheet = false
                }
            )
        }
    }
}

@Composable
fun NoteCardItem(
    note: NoteEntity,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onColorChange: (Int) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = rememberAppHaptic()
    var showMenu by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    val isDark = MaterialTheme.colorScheme.background.red < 0.5f
    val palettePair = if (isDark) {
        NoteColorPaletteDark.getOrElse(note.colorIndex) { NoteColorPaletteDark[0] }
    } else {
        NoteColorPalette.getOrElse(note.colorIndex) { NoteColorPalette[0] }
    }

    val cardBg = palettePair.first
    val textColor = palettePair.second

    val updatedJalali = JalaliCalendar.fromEpochMillis(note.updatedAt)
    val dateStr = "${JalaliCalendar.toPersianDigits(updatedJalali.year.toString())}/${JalaliCalendar.toPersianDigits("%02d".format(updatedJalali.month))}/${JalaliCalendar.toPersianDigits("%02d".format(updatedJalali.day))}"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onEdit() }
            .testTag("note_card_${note.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(
            width = if (note.isPinned) 1.5.dp else 1.dp,
            color = if (note.isPinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (note.isPinned) 3.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Top Row: Category tag, Pin indicator & Action Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = note.category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (note.tags.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val tagList = note.tags.split(",", "،").filter { it.isNotBlank() }
                        tagList.take(2).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = "#${tag.trim()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.onLightTick()
                            onTogglePin()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (note.isPinned) "برداشتن سنجاق" else "سنجاق کردن",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = {
                                haptic.onLightTick()
                                showMenu = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "عملیات بیشتر",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("ویرایش") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("کپی متن") },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    val fullNote = "${note.title}\n\n${note.content}"
                                    clipboardManager.setText(AnnotatedString(fullNote))
                                    Toast.makeText(context, "متن یادداشت در حافظه کپی شد", Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("اشتراک‌گذاری") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, note.title)
                                        putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری یادداشت"))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("تغییر رنگ") },
                                leadingIcon = { Icon(Icons.Default.ColorLens, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showColorPicker = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("حذف یادداشت", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Note Title
            if (note.title.isNotBlank()) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Markdown Rendered Note Content Preview
            MarkdownRenderedView(
                markdown = note.content,
                textColor = textColor,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Footer: Date & Word stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.6f)
                )

                val wordCount = note.content.split("\\s+".toRegex()).count { it.isNotBlank() }
                Text(
                    text = "${JalaliCalendar.toPersianDigits(wordCount.toString())} کلمه",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.6f)
                )
            }
        }
    }

    // Color Picker Dialog
    if (showColorPicker) {
        AlertDialog(
            onDismissRequest = { showColorPicker = false },
            title = { Text("انتخاب رنگ یادداشت", fontWeight = FontWeight.Bold) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val palette = if (isDark) NoteColorPaletteDark else NoteColorPalette
                    palette.forEachIndexed { index, pair ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(pair.first)
                                .border(
                                    width = if (note.colorIndex == index) 2.5.dp else 1.dp,
                                    color = if (note.colorIndex == index) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    haptic.onLightTick()
                                    onColorChange(index)
                                    showColorPicker = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (note.colorIndex == index) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = pair.second,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showColorPicker = false }) {
                    Text("بستن")
                }
            }
        )
    }
}

/**
 * Professional Note Markdown Editor BottomSheet Modal
 * Includes Markdown input tools (Bold, Italic, Headings, Lists, Checkboxes, Quotes, Code),
 * live tabs for Write & Preview, color styling, category and tags.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteMarkdownEditorModal(
    note: NoteEntity?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, category: String, colorIndex: Int, isPinned: Boolean, tags: String) -> Unit
) {
    val haptic = rememberAppHaptic()
    val isDark = MaterialTheme.colorScheme.background.red < 0.5f

    var title by remember { mutableStateOf(note?.title ?: "") }
    var contentTextFieldValue by remember { mutableStateOf(TextFieldValue(note?.content ?: "")) }
    var selectedCategory by remember { mutableStateOf(note?.category ?: "عمومی") }
    var colorIndex by remember { mutableIntStateOf(note?.colorIndex ?: 0) }
    var isPinned by remember { mutableStateOf(note?.isPinned ?: false) }
    var tags by remember { mutableStateOf(note?.tags ?: "") }

    var editorTab by remember { mutableIntStateOf(0) } // 0: Editor, 1: Markdown Preview

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Helper to insert markdown tags at cursor or wrap selection
    fun insertMarkdown(prefix: String, suffix: String = "", placeholder: String = "") {
        haptic.onLightTick()
        val text = contentTextFieldValue.text
        val selection = contentTextFieldValue.selection
        val selectedText = if (selection.start != selection.end) {
            text.substring(selection.min, selection.max)
        } else {
            placeholder
        }

        val newText = text.substring(0, selection.min) + prefix + selectedText + suffix + text.substring(selection.max)
        val newCursorPos = selection.min + prefix.length + selectedText.length + suffix.length
        contentTextFieldValue = TextFieldValue(
            text = newText,
            selection = androidx.compose.ui.text.TextRange(newCursorPos)
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header with Save and Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (note == null) "یادداشت جدید" else "ویرایش یادداشت",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    TextButton(
                        onClick = {
                            val contentStr = contentTextFieldValue.text
                            if (title.isBlank() && contentStr.isBlank()) {
                                onDismiss()
                            } else {
                                haptic.onTaskCompleted()
                                onSave(title, contentStr, selectedCategory, colorIndex, isPinned, tags)
                            }
                        },
                        modifier = Modifier.testTag("save_note_button")
                    ) {
                        Text(
                            text = "ذخیره یادداشت",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Title Input
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("عنوان یادداشت (اختیاری)...", fontSize = 16.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input"),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Tab Row for Editor vs Preview
                SecondaryTabRow(
                    selectedTabIndex = editorTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    Tab(
                        selected = editorTab == 0,
                        onClick = {
                            haptic.onLightTick()
                            editorTab = 0
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ویرایش متن (مارک‌داون)")
                            }
                        }
                    )
                    Tab(
                        selected = editorTab == 1,
                        onClick = {
                            haptic.onLightTick()
                            editorTab = 1
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("پیش‌نمایش زنده")
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (editorTab == 0) {
                    // Markdown Quick Formatting Toolbar
                    MarkdownFormattingToolbar(
                        onBold = { insertMarkdown("**", "**", "متن پررنگ") },
                        onItalic = { insertMarkdown("*", "*", "متن مایل") },
                        onHeading = { insertMarkdown("\n## ", "", "عنوان بخش") },
                        onChecklist = { insertMarkdown("\n- [ ] ", "", "مورد چک‌لیست") },
                        onBulletList = { insertMarkdown("\n- ", "", "مورد لیست") },
                        onNumberedList = { insertMarkdown("\n1. ", "", "مورد شماره‌دار") },
                        onQuote = { insertMarkdown("\n> ", "", "نقل‌قول") },
                        onCode = { insertMarkdown("`", "`", "کد") },
                        onDivider = { insertMarkdown("\n\n---\n\n") }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Markdown-style Input Area
                    OutlinedTextField(
                        value = contentTextFieldValue,
                        onValueChange = { contentTextFieldValue = it },
                        placeholder = {
                            Text(
                                "متن یادداشت با پشتیبانی از مارک‌داون:\n**متن پررنگ**\n## سرتیتر\n- [ ] چک‌لیست\n- لیست نقطه‌ای",
                                fontSize = 14.sp,
                                lineHeight = 22.sp
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 320.dp)
                            .testTag("note_content_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        )
                    )
                } else {
                    // Live Markdown Preview Panel
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 340.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                if (contentTextFieldValue.text.isBlank()) {
                                    Text(
                                        text = "متنی برای نمایش پیش‌نمایش وجود ندارد.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    MarkdownRenderedView(
                                        markdown = contentTextFieldValue.text,
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                        maxLines = Int.MAX_VALUE
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Color Picker Row
                Text(
                    text = "رنگ پس‌زمینه یادداشت",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val palette = if (isDark) NoteColorPaletteDark else NoteColorPalette
                    palette.forEachIndexed { index, pair ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(pair.first)
                                .border(
                                    width = if (colorIndex == index) 2.5.dp else 1.dp,
                                    color = if (colorIndex == index) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    haptic.onLightTick()
                                    colorIndex = index
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (colorIndex == index) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = pair.second,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Category Selection
                Text(
                    text = "دسته‌بندی",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val editorCategories = NoteCategories.filter { it != "همه" }
                    items(editorCategories) { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.onLightTick()
                                    selectedCategory = cat
                                }
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tags Input
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    placeholder = { Text("برچسب‌ها (با کاما جدا کنید: ایده، مهم، کار)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Label, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Pin Switch & Live Word Stats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = isPinned,
                            onCheckedChange = {
                                haptic.onLightTick()
                                isPinned = it
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "سنجاق در بالای یادداشت‌ها",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    val rawContent = contentTextFieldValue.text
                    val charCount = rawContent.length
                    val wordCount = rawContent.split("\\s+".toRegex()).count { it.isNotBlank() }
                    Text(
                        text = "${JalaliCalendar.toPersianDigits(wordCount.toString())} کلمه • ${JalaliCalendar.toPersianDigits(charCount.toString())} کاراکتر",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Fast Markdown Formatting Toolbar for quick text embellishments
 */
@Composable
fun MarkdownFormattingToolbar(
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onHeading: () -> Unit,
    onChecklist: () -> Unit,
    onBulletList: () -> Unit,
    onNumberedList: () -> Unit,
    onQuote: () -> Unit,
    onCode: () -> Unit,
    onDivider: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        LazyRow(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                IconButton(onClick = onBold, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.FormatBold, contentDescription = "پررنگ (Bold)", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onItalic, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.FormatItalic, contentDescription = "مایل (Italic)", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onHeading, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Title, contentDescription = "سرتیتر (Heading)", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onChecklist, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.CheckBox, contentDescription = "چک‌لیست (Checklist)", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onBulletList, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "لیست نقطه‌ای", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onNumberedList, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.FormatListNumbered, contentDescription = "لیست عددی", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onQuote, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.FormatQuote, contentDescription = "نقل‌قول (Quote)", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onCode, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Code, contentDescription = "کد (Code)", modifier = Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = onDivider, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.HorizontalRule, contentDescription = "خط جداکننده (Divider)", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Rich Markdown Renderer supporting Headings, Checklists, Bullet lists, Numbered lists,
 * Quotes, Code, Bold, Italic, Strikethrough, and Dividers in pure Jetpack Compose.
 */
@Composable
fun MarkdownRenderedView(
    markdown: String,
    textColor: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE
) {
    if (markdown.isBlank()) return

    val lines = markdown.lines()
    val displayLines = if (maxLines != Int.MAX_VALUE) lines.take(maxLines) else lines

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (line in displayLines) {
            val trimmed = line.trim()
            when {
                // Divider line
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    HorizontalDivider(
                        color = textColor.copy(alpha = 0.2f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                // Header 1
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("# ").trim(), textColor),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                }

                // Header 2
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("## ").trim(), textColor),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                // Header 3
                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("### ").trim(), textColor),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                // Checklist Completed
                trimmed.startsWith("- [x] ", ignoreCase = true) || trimmed.startsWith("* [x] ", ignoreCase = true) -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 1.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckBox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = parseInlineMarkdown(trimmed.substring(6), textColor),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = TextDecoration.LineThrough,
                                color = textColor.copy(alpha = 0.6f)
                            )
                        )
                    }
                }

                // Checklist Pending
                trimmed.startsWith("- [ ] ") || trimmed.startsWith("* [ ] ") -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 1.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = parseInlineMarkdown(trimmed.substring(6), textColor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor
                        )
                    }
                }

                // Bullet List
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(vertical = 1.dp)
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(trimmed.substring(2), textColor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            lineHeight = 22.sp
                        )
                    }
                }

                // Blockquote
                trimmed.startsWith("> ") -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(textColor.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = parseInlineMarkdown(trimmed.removePrefix("> ").trim(), textColor),
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = textColor.copy(alpha = 0.9f)
                        )
                    }
                }

                // Code block line
                trimmed.startsWith("```") -> {
                    // Skip code fence line or render subtle divider
                }

                // Standard Paragraph
                else -> {
                    if (trimmed.isNotEmpty()) {
                        Text(
                            text = parseInlineMarkdown(line, textColor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
        }

        if (maxLines != Int.MAX_VALUE && lines.size > maxLines) {
            Text(
                text = "...",
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.5f)
            )
        }
    }
}

/**
 * Parses bold (**text**), italic (*text*), strikethrough (~~text~~), and inline code (`code`)
 */
fun parseInlineMarkdown(text: String, defaultColor: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val len = text.length

        while (i < len) {
            // Bold: **...**
            if (i + 1 < len && text[i] == '*' && text[i + 1] == '*') {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = defaultColor)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }

            // Strikethrough: ~~...~~
            if (i + 1 < len && text[i] == '~' && text[i + 1] == '~') {
                val end = text.indexOf("~~", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = defaultColor.copy(alpha = 0.7f))) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }

            // Italic: *...*
            if (text[i] == '*') {
                val end = text.indexOf('*', i + 1)
                if (end != -1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = defaultColor)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                    continue
                }
            }

            // Inline code: `...`
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = defaultColor.copy(alpha = 0.1f),
                            color = defaultColor
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                    continue
                }
            }

            append(text[i])
            i++
        }
    }
}
