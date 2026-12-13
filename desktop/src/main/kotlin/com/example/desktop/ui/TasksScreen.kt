package com.example.desktop.ui

import com.example.ui.theme.surfaceDepth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.ui.graphics.Color
import com.example.desktop.AppState

@Composable
fun TasksScreen(state: AppState) {
    val tasks by state.repository.tasks.collectAsState()
    val today = remember { JalaliCalendar.now() }
    var filter by remember { mutableStateOf(TaskFilter.TODAY) }
    var category by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    // null = no editor; a task with id 0 = new task.
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    val searchFocus = remember { FocusRequester() }

    LaunchedEffect(state.newTaskRequests) {
        if (state.newTaskRequests > 0) editing = TaskEntity(title = "", dueDateJalali = today.formatNumeric(false))
    }
    LaunchedEffect(state.searchRequests) { if (state.searchRequests > 0) runCatching { searchFocus.requestFocus() } }

    var tag by remember { mutableStateOf<String?>(null) }
    val visible = remember(tasks, filter, category, query, tag) { TaskFilters.select(tasks, filter, category, query, today, tag) }

    Row(Modifier.fillMaxSize()) {
        // Sidebar: smart lists and categories.
        Column(Modifier.width(240.dp).fillMaxHeight().padding(16.dp)) {
            Text("فهرست‌ها", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            TaskFilter.entries.forEach { f ->
                SidebarItem(f.title, TaskFilters.count(tasks, f, today), selected = filter == f && category == null) {
                    filter = f; category = null
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("دسته‌ها", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            val categories = remember(tasks) { TaskFilters.categoryNames(tasks) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                categories.forEach { name ->
                    val count = tasks.count { !it.isCompleted && it.category == name }
                    val dot = MaterialTheme.colorScheme.primary
                    SidebarItem(name, count, selected = category == name, dot = dot) {
                        category = name; filter = TaskFilter.ALL
                    }
                }
                val tagCounts = remember(tasks) { com.example.util.Tags.counts(tasks.filter { !it.isCompleted }.map { it.tags }) }
                if (tagCounts.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    Text("برچسب‌ها", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                    tagCounts.forEach { (name, count) ->
                        SidebarItem("#$name", count, selected = tag == name) {
                            tag = if (tag == name) null else name
                        }
                    }
                }
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Main list.
        Column(Modifier.weight(1f).fillMaxHeight()) {
            ScreenHeader(
                title = category ?: filter.title,
                subtitle = fa(today.formatDetailed()) + "، " + fa(visible.size) + " وظیفه" +
                    com.example.util.DailyGoal.todayProgress(tasks, today).let { (done, total) ->
                        if (total > 0) fa(" · امروز $done از $total انجام شد") else ""
                    }
            ) {
                // Overdue tasks (shown in «امروز» and «عقب‌افتاده») move to today in one click.
                val overdue = visible.filter { isOverdue(it, today) }
                if (overdue.isNotEmpty() && (filter == TaskFilter.TODAY || filter == TaskFilter.OVERDUE)) {
                    OutlinedButton(onClick = { state.moveToTodayWithUndo(overdue, today.formatNumeric(false)) }) {
                        Text(fa("انتقال ${overdue.size} عقب‌افتاده به امروز"))
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Button(onClick = { editing = TaskEntity(title = "", dueDateJalali = today.formatNumeric(false), category = category ?: "کاری") }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("وظیفه جدید  (Ctrl+N)")
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("جستجو در عنوان، توضیح و دسته…  (Ctrl+F)") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp).focusRequester(searchFocus)
            )
            Spacer(Modifier.height(12.dp))
            if (visible.isEmpty()) {
                EmptyState(
                    Icons.Outlined.TaskAlt,
                    if (query.isBlank()) "چیزی در این فهرست نیست" else "نتیجه‌ای پیدا نشد",
                    if (query.isBlank()) "با «وظیفه جدید» یا Ctrl+N یک کار اضافه کنید." else "عبارت دیگری را جستجو کنید."
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(start = 28.dp, end = 28.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskFilters.groupByDate(visible).forEach { (date, group) ->
                        item(key = "h-$date") {
                            Box(smoothItem()) {
                                val d = JalaliDate.parse(date)
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)) {
                                    Text(
                                        relativeDateLabel(d, today),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (d != null && d.toEpochDay() < today.toEpochDay() && filter != TaskFilter.COMPLETED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(fa(group.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        items(group, key = { it.syncId }) { task ->
                            Box(smoothItem()) {
                                TaskRow(
                                    task = task,
                                    today = today,
                                    selected = editing?.id == task.id,
                                    onToggle = { state.io { state.repository.setCompleted(task, !task.isCompleted) } },
                                    onOpen = { editing = task },
                                    onDelete = { state.deleteTasksWithUndo(listOf(task)); if (editing?.id == task.id) editing = null }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Editor pane.
        AnimatedVisibility(visible = editing != null) {
            Row(Modifier.fillMaxHeight()) {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                editing?.let { t ->
                    TaskEditor(
                        task = t,
                        onSave = { edit -> val snapshot = t; state.io { state.repository.saveEdits(snapshot, edit) }; editing = null },
                        onDelete = { state.deleteTasksWithUndo(listOf(t)); editing = null },
                        onClose = { editing = null },
                        onDuplicate = {
                            val copy = com.example.util.TaskActions.duplicate(t)
                            state.io {
                                val id = state.repository.saveTask(copy)
                                editing = copy.copy(id = id)
                                state.notify("کپی وظیفه ساخته شد")
                            }
                        },
                        modifier = Modifier.width(420.dp).fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarItem(title: String, count: Int, selected: Boolean, dot: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        if (dot != null) { ColorDot(dot); Spacer(Modifier.width(10.dp)) }
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (count > 0) Text(fa(count), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun TaskRow(
    task: TaskEntity,
    today: JalaliDate,
    selected: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    compact: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val scheme = MaterialTheme.colorScheme
    val style = com.example.ui.theme.LocalGlassStyle.current
    val shape = style.panelShape(12.dp)
    Surface(
        shape = shape,
        color = when {
            selected -> scheme.primaryContainer.copy(alpha = 0.55f)
            hovered -> scheme.surfaceContainerHigh
            else -> scheme.surfaceContainerLow
        },
        border = if (selected) null else style.rim,
        modifier = Modifier
            .fillMaxWidth()
            .surfaceDepth(style, shape, selected)
            .border(if (selected) 1.dp else 0.dp, if (selected) scheme.primary else Color.Transparent, shape)
            .hoverable(interaction)
            .clickable(onClick = onOpen)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 12.dp)) {
            CompletionCircle(task.isCompleted, priorityColor(task.priority), onToggle)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    color = if (task.isCompleted) scheme.onSurfaceVariant else scheme.onSurface
                )
                if (!compact) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ColorDot(task.categoryColor(), 8)
                            Spacer(Modifier.width(5.dp))
                            Text(task.category, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                        task.dueTime?.let { MetaChip(fa(it), Icons.Outlined.Schedule) }
                        if (isOverdue(task, today)) MetaChip("عقب‌افتاده", color = scheme.error)
                        if (task.recurrence != TaskRecurrence.NONE) MetaChip(task.recurrence.titleFa, Icons.Outlined.Repeat)
                        if (task.hasAlarm) Icon(Icons.Outlined.AlarmOn, contentDescription = "یادآور", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        com.example.util.NoteChecklist.progress(task.description)?.let { (done, total) ->
                            MetaChip(fa("زیرکار $done/$total"), Icons.Outlined.Checklist, color = scheme.primary)
                        }
                        com.example.util.Tags.parse(task.tags).take(3).forEach { MetaChip("#$it", color = scheme.primary) }
                    }
                }
            }
            PriorityBadge(task.priority)
            Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                if (hovered || selected) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف", tint = scheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun CompletionCircle(done: Boolean, color: androidx.compose.ui.graphics.Color, onToggle: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(24.dp)
            .background(if (done) color else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
            .border(2.dp, color, CircleShape)
            .clickable(onClick = onToggle)
            .onKeyEvent { it.type == KeyEventType.KeyUp && (it.key == Key.Spacebar).also { hit -> if (hit) onToggle() } }
    ) {
        if (done) Icon(Icons.Outlined.Check, contentDescription = "انجام شد", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
    }
}
