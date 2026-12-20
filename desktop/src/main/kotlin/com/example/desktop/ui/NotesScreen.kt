package com.example.desktop.ui

import com.example.ui.theme.surfaceDepth
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.util.NoteChecklist
import com.example.util.NoteTools
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Save
import com.example.util.NoteList
import com.example.util.NoteSortOrder
import com.example.util.Tags
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import com.example.data.NoteEntity
import com.example.data.TaskCategories
import com.example.desktop.AppState


@Composable
fun NotesScreen(state: AppState) {
    val notes by state.repository.notes.collectAsState()
    var query by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<NoteEntity?>(null) }
    val today = remember { JalaliCalendar.now() }
    val tagCounts = remember(notes) { Tags.counts(notes.map { it.tags }) }
    // A tag that no note carries any more (last one deleted or edited) stops filtering.
    val activeTag = tag?.takeIf { t -> tagCounts.any { Tags.key(it.first) == Tags.key(t) } }
    var sort by remember { mutableStateOf(NoteSortOrder.entries.firstOrNull { it.name == state.store.getSetting("ui.noteSort") } ?: NoteSortOrder.UPDATED) }
    val visible = remember(notes, query, activeTag, sort) { NoteList.build(notes, query, activeTag, sort) }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            val clipboardAll = LocalClipboardManager.current
            ScreenHeader("یادداشت‌ها", fa(notes.size) + " یادداشت") {
                var sortOpen by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { sortOpen = true }) { Text("مرتب‌سازی: " + sort.titleFa) }
                    DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                        NoteSortOrder.entries.forEach { order ->
                            DropdownMenuItem(text = { Text(order.titleFa) }, onClick = {
                                sortOpen = false; sort = order
                                state.io { state.store.setSetting("ui.noteSort", order.name) }
                            })
                        }
                        DropdownMenuItem(enabled = editing == null,
                            text = { Text("ورود متن یا فهرست Keep از Takeout (JSON)") },
                            onClick = {
                                sortOpen = false
                                chooseFile("Google Keep", java.awt.FileDialog.LOAD, "*.json")?.let { file ->
                                    state.io {
                                        try {
                                            val draft = file.inputStream().use { com.example.googlesync.KeepTransfer.draft(it) }
                                            if (editing == null) editing = draft
                                        } catch (_: Exception) {
                                            state.notify("فایل JSON یک یادداشت متنی یا فهرست Keep را انتخاب کنید.")
                                        }
                                    }
                                }
                            })
                        if (notes.isNotEmpty()) {
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text(fa("کپی همه یادداشت‌ها (${notes.size})")) }, onClick = {
                                sortOpen = false
                                clipboardAll.setText(AnnotatedString(NoteTools.exportAll(notes)))
                                state.notify("همه یادداشت‌ها کپی شد")
                            })
                            DropdownMenuItem(text = { Text(fa("ذخیره همه در فایل متنی (${notes.size})…")) }, onClick = {
                                sortOpen = false
                                exportTxt(state, NoteTools.exportAllFileName(today), NoteTools.exportAll(notes))
                            })
                        }
                    }
                }
                Button(onClick = { editing = NoteEntity(dateJalali = today.formatNumeric(false), content = "") }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("یادداشت جدید")
                }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("جستجو در عنوان، متن و برچسب‌ها…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)
            )
            if (tagCounts.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 10.dp)
                ) {
                    FilterChip(selected = activeTag == null, onClick = { tag = null }, label = { Text("همه برچسب‌ها") })
                    tagCounts.forEach { (name, count) ->
                        FilterChip(
                            selected = activeTag == name,
                            onClick = { tag = if (activeTag == name) null else name },
                            label = { Text("#$name  ${fa(count)}") }
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(16.dp))
            }
            if (visible.isEmpty()) {
                EmptyState(Icons.Outlined.EditNote, "یادداشتی نیست", "ایده‌ها، صورت‌جلسه‌ها و فهرست‌هایتان را اینجا بنویسید.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(260.dp),
                    contentPadding = PaddingValues(start = 28.dp, end = 28.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visible, key = { it.syncId }) { n ->
                        Box(smoothItem()) {
                            NoteCard(
                                n,
                                selected = editing?.id == n.id,
                                onTogglePin = { state.io { state.repository.saveNoteEdits(n) { it.copy(isPinned = !it.isPinned) } } },
                                onToggleItem = { line -> state.io { state.repository.saveNoteEdits(n) { it.copy(content = NoteChecklist.toggle(it.content, line)) } } }
                            ) { editing = n }
                        }
                    }
                }
            }
        }
        editing?.let { n ->
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            NoteEditor(
                note = n,
                onSave = { edit -> state.io { state.repository.saveNoteEdits(n, edit) }; editing = null },
                onDelete = { state.deleteNoteWithUndo(n); editing = null },
                onClose = { editing = null },
                onDuplicate = {
                    val copy = NoteTools.duplicate(n)
                    state.io {
                        val id = state.repository.saveNote(copy)
                        editing = copy.copy(id = id)
                        state.notify("کپی یادداشت ساخته شد")
                    }
                },
                onExport = { name, text -> exportTxt(state, name, text) },
                onToTasks = {
                    state.io {
                        val tasks = NoteTools.toTasks(n)
                        tasks.forEach { state.repository.saveTask(it) }
                        state.notify(if (tasks.isEmpty()) "موردی برای تبدیل به وظیفه پیدا نشد" else fa("${tasks.size} وظیفه از این یادداشت ساخته شد"))
                    }
                },
                modifier = Modifier.width(440.dp).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun NoteCard(note: NoteEntity, selected: Boolean, onTogglePin: () -> Unit, onToggleItem: (Int) -> Unit, onClick: () -> Unit) {
    // Notes share the theme accent (stored colours are kept for sync but not painted).
    val accent = MaterialTheme.colorScheme.primary
    val style = com.example.ui.theme.LocalGlassStyle.current
    val shape = style.panelShape(14.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) null else style.rim,
        modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp)
            .surfaceDepth(style, shape, selected)
            .border(if (selected) 1.5.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorDot(accent)
                Spacer(Modifier.width(8.dp))
                Text(note.title.ifBlank { "بدون عنوان" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = onTogglePin, modifier = Modifier.size(28.dp)) {
                    Icon(
                        if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (note.isPinned) "برداشتن سنجاق" else "سنجاق کردن",
                        tint = if (note.isPinned) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val items = remember(note.content) { NoteChecklist.items(note.content).associateBy { it.lineIndex } }
            if (items.isEmpty()) {
                Text(note.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 5, overflow = TextOverflow.Ellipsis)
            } else {
                val done = items.values.count { it.done }
                Text(fa("$done از ${items.size} انجام شد"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                note.content.lines().take(7).forEachIndexed { index, line ->
                    val item = items[index]
                    if (item != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onToggleItem(index) }) {
                            Checkbox(checked = item.done, onCheckedChange = { onToggleItem(index) }, modifier = Modifier.size(28.dp))
                            Text(
                                item.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                textDecoration = if (item.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else if (line.isNotBlank()) {
                        Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                JalaliDate.parse(note.dateJalali)?.let { MetaChip(fa("${it.day} ${it.getMonthName()}")) }
                Tags.parse(note.tags).take(3).forEach { MetaChip("#$it", color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

@Composable
private fun NoteEditor(
    note: NoteEntity,
    onSave: (edit: (NoteEntity) -> NoteEntity) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    onDuplicate: () -> Unit,
    onToTasks: () -> Unit,
    onExport: (fileName: String, text: String) -> Unit,
    modifier: Modifier
) {
    val clipboard = LocalClipboardManager.current
    var title by remember(note.id, note.syncId) { mutableStateOf(note.title) }
    var content by remember(note.id, note.syncId) { mutableStateOf(note.content) }
    var tags by remember(note.id, note.syncId) { mutableStateOf(note.tags) }
    // The stored colour is kept as is; the editor no longer offers colours.
    val color = note.tagColorHex
    var date by remember(note.id, note.syncId) { mutableStateOf(JalaliDate.parse(note.dateJalali) ?: JalaliCalendar.now()) }
    fun currentDraft() = note.copy(title = title.trim(), content = content.trim(), tags = Tags.format(Tags.parse(tags)), dateJalali = date.formatNumeric(false))
    fun save() {
        if (content.isBlank() && title.isBlank()) return
        val t = title.trim(); val c = content.trim(); val g = Tags.format(Tags.parse(tags)); val col = color; val d = date.formatNumeric(false)
        onSave { current -> current.copy(title = t, content = c, tags = g, tagColorHex = col, dateJalali = d) }
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.onPreviewKeyEvent { e ->
        when {
            e.type != KeyEventType.KeyDown -> false
            e.isCtrlPressed && e.key == Key.S -> { save(); true }
            e.key == Key.Escape -> { onClose(); true }
            else -> false
        }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (note.id == 0L) "یادداشت جدید" else "ویرایش یادداشت", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (note.id != 0L) {
                    IconButton(onClick = onToTasks) { Icon(Icons.Outlined.AddTask, contentDescription = "تبدیل به وظیفه") }
                    IconButton(onClick = { clipboard.setText(AnnotatedString(NoteTools.shareText(currentDraft()))) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "کپی متن یادداشت")
                    }
                    IconButton(onClick = {
                        val current = currentDraft()
                        onExport(NoteTools.fileName(current), NoteTools.shareText(current))
                    }) { Icon(Icons.Outlined.Save, contentDescription = "ذخیره به‌صورت فایل متنی (.txt)") }
                    IconButton(onClick = onDuplicate) { Icon(Icons.Outlined.FileCopy, contentDescription = "تکثیر یادداشت") }
                }
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "بستن (Esc)") }
            }
            Spacer(Modifier.height(16.dp))
            var keepHint by remember(note.syncId) { mutableStateOf("") }
            TextButton(enabled = title.isNotBlank() || content.isNotBlank(), onClick = {
                clipboard.setText(AnnotatedString(NoteTools.shareText(currentDraft())))
                keepHint = "متن کپی شد. در Keep یک یادداشت بسازید و متن را بچسبانید."
                try {
                    java.awt.Desktop.getDesktop().browse(java.net.URI("https://keep.google.com/"))
                } catch (_: Exception) {
                    keepHint = "متن کپی شد. keep.google.com را در مرورگر باز کنید."
                }
            }) { Text("کپی و باز کردن Google Keep") }
            if (keepHint.isNotEmpty()) Text(keepHint, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(title, { title = it }, label = { Text("عنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (content.isBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("قالب:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    NoteTools.TEMPLATES.forEach { template ->
                        AssistChip(
                            onClick = {
                                content = template.content
                                if (title.isBlank()) title = template.noteTitle
                                tags = Tags.format(Tags.parse(tags) + Tags.parse(template.tags))
                            },
                            label = { Text(template.titleFa) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                content, { content = NoteTools.limitInput(it) }, label = { Text("متن") }, minLines = 10, modifier = Modifier.fillMaxWidth(),
                supportingText = if (content.isNotBlank()) {
                    {
                        val (w, c) = remember(content) { NoteTools.counts(content) }
                        val tooBig = remember(content) { !com.example.sync.SyncLimits.fitsInCloud(NoteEntity(dateJalali = "", content = content)) }
                        Column {
                            Text(fa("$w کلمه · $c نویسه" + if (NoteTools.nearLimit(content)) " · ${content.length} از ${NoteTools.MAX_CONTENT_CHARS}" else ""))
                            if (tooBig) Text(
                                "این یادداشت بیش از 1 مگابایت است و همگام‌سازی ابری نمی‌شود؛ روی همین کامپیوتر ذخیره می‌ماند و می‌توانید آن را به‌صورت فایل متنی ذخیره کنید.".let(::fa),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else null
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(tags, { tags = it }, label = { Text("برچسب‌ها (با ویرگول جدا کنید)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            FieldLabel("تاریخ")
            DateField(date) { date = it }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = ::save) { Text("ذخیره  (Ctrl+S)") }
                OutlinedButton(onClick = onClose) { Text("انصراف") }
                Spacer(Modifier.weight(1f))
                if (note.id != 0L) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text("حذف", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

/** Saves [text] to a .txt file the user picks, and reports the outcome. */
private fun exportTxt(state: AppState, name: String, text: String) {
    try {
        val file = saveTextFile("ذخیره فایل متنی", name, text) ?: return
        state.notify("در «${file.name}» ذخیره شد")
    } catch (e: Exception) {
        state.notify("ذخیره فایل انجام نشد")
    }
}
