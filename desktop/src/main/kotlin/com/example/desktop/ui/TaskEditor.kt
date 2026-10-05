package com.example.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.MonthLayout
import com.example.calendar.PersianHolidays
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.util.TaskTimeInput

/** Side-pane editor for a new (id 0) or existing task. Ctrl+Enter or Ctrl+S saves, Esc closes. */
@Composable
fun TaskEditor(
    task: TaskEntity,
    onSave: (edit: (TaskEntity) -> TaskEntity) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Saves an open copy of the task (existing tasks only). */
    onDuplicate: (() -> Unit)? = null
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var title by remember(task.id, task.syncId) { mutableStateOf(task.title) }
    var description by remember(task.id, task.syncId) { mutableStateOf(task.description) }
    var date by remember(task.id, task.syncId) { mutableStateOf(JalaliDate.parse(task.dueDateJalali) ?: JalaliCalendar.now()) }
    var time by remember(task.id, task.syncId) { mutableStateOf(task.dueTime?.let { fa(it) } ?: "") }
    var category by remember(task.id, task.syncId) { mutableStateOf(task.category) }
    var priority by remember(task.id, task.syncId) { mutableStateOf(task.priority) }
    var recurrence by remember(task.id, task.syncId) { mutableStateOf(task.recurrence) }
    var interval by remember(task.id, task.syncId) { mutableStateOf(task.recurrenceInterval.toString()) }
    var alarm by remember(task.id, task.syncId) { mutableStateOf(task.hasAlarm) }
    var tags by remember(task.id, task.syncId) { mutableStateOf(task.tags) }
    var showErrors by remember(task.id, task.syncId) { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }

    val timeResult = TaskTimeInput.parse(time)
    val titleError = title.isBlank()
    val timeError = timeResult is TaskTimeInput.Result.Invalid

    fun save() {
        showErrors = true
        if (titleError || timeError) return
        val newTitle = title.trim()
        val newDescription = description.trim()
        val newDate = date.formatNumeric(false)
        val newTime = (timeResult as? TaskTimeInput.Result.Valid)?.hhmm
        val newCategory = category
        val newPriority = priority
        val newRecurrence = recurrence
        val newInterval = com.example.calendar.PersianText.toLatinDigits(interval).toIntOrNull()?.coerceIn(1, 365) ?: 1
        val newAlarm = alarm
        val newTags = com.example.util.Tags.format(com.example.util.Tags.parse(tags))
        // Only the fields this editor shows are applied, to the task as stored at save time.
        onSave { current ->
            current.copy(
                title = newTitle,
                description = newDescription,
                dueDateJalali = newDate,
                dueTime = newTime,
                category = newCategory,
                categoryColor = if (newCategory == current.category) current.categoryColor else null,
                priority = newPriority,
                recurrence = newRecurrence,
                recurrenceInterval = newInterval,
                hasAlarm = newAlarm,
                tags = newTags
            )
        }
    }

    LaunchedEffect(task.id, task.syncId) { if (task.id == 0L) runCatching { titleFocus.requestFocus() } }

    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.onPreviewKeyEvent { e ->
        when {
            e.type != KeyEventType.KeyDown -> false
            e.isCtrlPressed && (e.key == Key.Enter || e.key == Key.S) -> { save(); true }
            e.key == Key.Escape -> { onClose(); true }
            else -> false
        }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (task.id == 0L) "وظیفه جدید" else "ویرایش وظیفه", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (task.id != 0L) {
                    IconButton(onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(com.example.util.TaskActions.shareText(task, JalaliCalendar.now())))
                    }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "کپی متن وظیفه") }
                    if (onDuplicate != null) {
                        IconButton(onClick = onDuplicate) { Icon(Icons.Outlined.FileCopy, contentDescription = "تکثیر وظیفه") }
                    }
                }
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "بستن (Esc)") }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("عنوان") }, singleLine = true,
                isError = showErrors && titleError,
                supportingText = if (showErrors && titleError) ({ Text("عنوان را وارد کنید") }) else null,
                modifier = Modifier.fillMaxWidth().focusRequester(titleFocus)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text("توضیحات") }, minLines = 3, maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            // Subtasks are `- [ ]` lines of the description (the same format the phone uses).
            androidx.compose.material3.TextButton(onClick = { description = com.example.util.NoteChecklist.appendItem(description) }) {
                Text("+ افزودن زیرکار")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = tags, onValueChange = { tags = it },
                label = { Text("برچسب‌ها (با کاما جدا کنید)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            FieldLabel("تاریخ")
            DateField(date) { date = it }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = time, onValueChange = { time = it },
                label = { Text(com.example.calendar.PersianText.toPersianDigits("ساعت (مثلاً 14:30) — خالی = تمام روز")) }, singleLine = true,
                isError = timeError,
                supportingText = if (timeError) ({ Text(com.example.calendar.PersianText.toPersianDigits("ساعت معتبر نیست؛ به شکل 09:30 بنویسید")) }) else null,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            FieldLabel("دسته")
            val categoryOptions = TaskCategories.ALL_CATEGORIES.map { it.titleFa }.let { builtIn -> if (task.category.isNotBlank() && task.category !in builtIn) builtIn + task.category else builtIn }
            FlowChips(categoryOptions, category) { category = it }
            Spacer(Modifier.height(16.dp))
            FieldLabel("اولویت")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.entries.sortedByDescending { it.level }.forEach { p ->
                    FilterChip(
                        selected = priority == p, onClick = { priority = p },
                        label = { Text(if (p == TaskPriority.URGENT) "فوری" else p.titleFa) },
                        leadingIcon = { ColorDot(priorityColor(p)) }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            FieldLabel("تکرار")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TaskRecurrence.entries.forEach { r ->
                    FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(r.titleFa) })
                }
            }
            if (recurrence != TaskRecurrence.NONE) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = interval, onValueChange = { interval = it },
                    label = { Text("هر چند ${if (recurrence == TaskRecurrence.DAILY) "روز" else if (recurrence == TaskRecurrence.WEEKLY) "هفته" else "ماه"}") },
                    singleLine = true, modifier = Modifier.width(180.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("یادآور", style = MaterialTheme.typography.bodyLarge)
                    Text("اعلان ویندوز در زمان وظیفه (وقتی برنامه باز است)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = alarm, onCheckedChange = { alarm = it })
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = ::save) { Text("ذخیره  (Ctrl+S)") }
                OutlinedButton(onClick = onClose) { Text("انصراف") }
                Spacer(Modifier.weight(1f))
                if (task.id != 0L) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("حذف", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
fun FlowChips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { o ->
                    FilterChip(
                        selected = o == selected, onClick = { onSelect(o) }, label = { Text(o) },
                        leadingIcon = null
                    )
                }
            }
        }
    }
}

/** A date button with quick picks and a month popup (Jalali, Saturday first, holidays in red). */
@Composable
fun DateField(date: JalaliDate, onChange: (JalaliDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val today = remember { JalaliCalendar.now() }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            OutlinedButton(onClick = { open = true }) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(fa(date.formatDetailed()))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                MiniMonth(initial = date, selected = date, onPick = { onChange(it); open = false })
            }
        }
        TextButton(onClick = { onChange(today) }) { Text("امروز") }
        TextButton(onClick = { onChange(today.plusDays(1)) }) { Text("فردا") }
        TextButton(onClick = { onChange(today.plusDays(7)) }) { Text("هفته بعد") }
    }
}

@Composable
fun MiniMonth(initial: JalaliDate, selected: JalaliDate?, onPick: (JalaliDate) -> Unit) {
    var month by remember { mutableStateOf(JalaliDate(initial.year, initial.month, 1)) }
    val today = remember { JalaliCalendar.now() }
    Column(Modifier.padding(12.dp).width(300.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.plusMonths(-1) }) { Icon(Icons.Outlined.ChevronRight, contentDescription = "ماه قبل") }
            Text("${month.getMonthName()} ${fa(month.year)}", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Outlined.ChevronLeft, contentDescription = "ماه بعد") }
        }
        Row { WEEKDAY_INITIALS.forEach { Text(it, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)) } }
        MonthLayout.weeks(month.year, month.month).forEach { week ->
            Row {
                week.forEachIndexed { i, day ->
                    Box(Modifier.weight(1f).height(36.dp), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val d = JalaliDate(month.year, month.month, day)
                            val isSel = d == selected
                            val holiday = i == 6 || PersianHolidays.getHoliday(d.year, d.month, d.day)?.isOfficialHoliday == true
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(32.dp)
                                    .background(if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(8.dp))
                                    .border(if (d == today && !isSel) 1.dp else 0.dp, if (d == today && !isSel) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable { onPick(d) }
                            ) {
                                Text(
                                    fa(day),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                                    color = when { isSel -> MaterialTheme.colorScheme.onPrimary; holiday -> com.example.ui.theme.AppTheme.status.holiday; else -> MaterialTheme.colorScheme.onSurface }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

val WEEKDAY_INITIALS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
