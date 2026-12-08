package com.example.ui.screens.notes

import com.example.ui.theme.AppTheme
import com.example.ui.theme.glassBackdrop
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.NoteEntity
import com.example.ui.components.LinkifiedText
import com.example.util.NoteChecklist
import com.example.util.NoteTools
import com.example.util.Tags

/**
 * Full-screen reading view of a note: headings, bullets and checklists drawn properly, links and
 * phone numbers tappable, checklist items ticked in place; editing is one tap away.
 */
@Composable
internal fun NoteReaderDialog(
    note: NoteEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onExportTxt: () -> Unit,
    onTogglePin: () -> Unit,
    onConvertToTasks: () -> Unit,
    onToggleChecklistItem: (Int) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Its own window: on Liquid Glass presets the page is clear, so paint the backdrop here.
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().glassBackdrop(AppTheme.glass).testTag("note_reader")) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("note_reader_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "بستن")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (note.isPinned) "برداشتن سنجاق" else "سنجاق کردن",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onConvertToTasks, modifier = Modifier.testTag("note_reader_to_tasks")) {
                        Icon(Icons.Outlined.AddTask, contentDescription = "تبدیل به وظیفه", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onExportTxt, modifier = Modifier.testTag("note_reader_export_txt")) {
                        Icon(Icons.Outlined.Description, contentDescription = "ذخیره به‌صورت فایل متنی", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Outlined.Share, contentDescription = "اشتراک‌گذاری", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("note_reader_edit")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "ویرایش", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    if (note.title.isNotBlank()) {
                        Text(note.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    val meta = remember(note.dateJalali, note.tags, note.content) {
                        val date = JalaliDate.parse(note.dateJalali)?.formatDetailed() ?: note.dateJalali
                        val (words, _) = NoteTools.counts(note.content)
                        val tags = Tags.parse(note.tags).joinToString("  ") { "#$it" }
                        listOf(date, PersianText.toPersianDigits("$words کلمه"), tags).filter { it.isNotBlank() }.joinToString(" · ")
                    }
                    Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    NoteBody(note, onToggleChecklistItem)
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun NoteBody(note: NoteEntity, onToggle: (Int) -> Unit) {
    val items = remember(note.content) { NoteChecklist.items(note.content).associateBy { it.lineIndex } }
    note.content.lines().forEachIndexed { index, line ->
        val item = items[index]
        when {
            item != null -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { onToggle(index) }.padding(vertical = 2.dp).testTag("note_reader_item_$index")
            ) {
                Icon(
                    if (item.done) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                    contentDescription = if (item.done) "انجام شده" else "انجام نشده",
                    tint = if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    item.text,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
            }
            line.isBlank() -> Spacer(Modifier.height(6.dp))
            line.trimStart().startsWith("#") -> Text(
                line.trimStart().trimStart('#').trim(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp)
            )
            BULLET.matches(line) -> Row {
                Text("•  ", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                LinkifiedText(BULLET.find(line)!!.groupValues[1], style = MaterialTheme.typography.bodyLarge)
            }
            else -> LinkifiedText(line, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private val BULLET = Regex("""^\s*[-*•]\s+(.*)$""")
