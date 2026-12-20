package com.example.desktop.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.calendar.DateConverter
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.MonthLayout
import com.example.calendar.PersianHolidays
import com.example.data.TaskEntity
import com.example.desktop.AppState
import com.example.util.Agenda
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow

import com.example.ui.theme.AppTheme

/** Days the agenda looks ahead. */
private const val AGENDA_DAYS = 30

@Composable
fun CalendarScreen(state: AppState) {
    val tasks by state.repository.tasks.collectAsState()
    val today = remember { JalaliCalendar.now() }
    var month by remember { mutableStateOf(JalaliDate(today.year, today.month, 1)) }
    var selected by remember { mutableStateOf(today) }
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    val byDate = remember(tasks) { tasks.groupBy { it.dueDateJalali } }
    var showConverter by remember { mutableStateOf(false) }
    var agenda by remember { mutableStateOf(false) }
    var showYearHolidays by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            val nextHoliday = remember(today) { PersianHolidays.nextHoliday(today) }
            val summary = remember(tasks, month) { Agenda.monthSummary(tasks, month.year, month.month) }
            ScreenHeader(
                title = if (agenda) "برنامه روزهای آینده" else "${month.getMonthName()} ${fa(month.year)}",
                subtitle = if (agenda) fa("$AGENDA_DAYS روز آینده، از امروز") else DateConverter.gregorianSpanOfJalaliMonth(month.year, month.month) +
                    (if (summary.total > 0) fa(" · ${summary.total} وظیفه، ${summary.done} انجام‌شده") else "") +
                    (nextHoliday?.let { (d, info) -> fa(" · تعطیلی بعدی: ${d.day} ${d.getMonthName()} (${info.title})") } ?: "")
            ) {
                SingleChoiceSegmentedButtonRow {
                    SegmentedButton(!agenda, { agenda = false }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("ماه") }
                    SegmentedButton(agenda, { agenda = true }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("برنامه") }
                }
                OutlinedButton(onClick = { showYearHolidays = true }) { Text("تعطیلات سال") }
                OutlinedButton(onClick = { showConverter = true }) { Text("تبدیل تاریخ") }
                if (!agenda) {
                    OutlinedButton(onClick = { month = JalaliDate(today.year, today.month, 1); selected = today }) { Text("امروز") }
                    IconButton(onClick = { month = month.plusMonths(-1) }) { Icon(Icons.Outlined.ChevronRight, contentDescription = "ماه قبل") }
                    IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Outlined.ChevronLeft, contentDescription = "ماه بعد") }
                }
            }
            if (agenda) {
                val days = remember(tasks) { Agenda.build(tasks, today, AGENDA_DAYS) }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(start = 28.dp, end = 28.dp, bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    days.forEach { day ->
                        item(key = "h" + day.date.formatNumeric(false)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                                Text(
                                    Agenda.dayLabelFa(day.date, today), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                    color = if (day.date == today) MaterialTheme.colorScheme.primary else if (day.holiday != null || day.date.dayOfWeek() == 6) AppTheme.status.holiday else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(fa("${day.date.day} ${day.date.getMonthName()}"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                day.holiday?.let {
                                    Spacer(Modifier.width(8.dp))
                                    Text(it.title, style = MaterialTheme.typography.labelMedium, color = AppTheme.status.holiday, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                }
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { selected = day.date; editing = TaskEntity(title = "", dueDateJalali = day.date.formatNumeric(false)) }) {
                                    Icon(Icons.Outlined.Add, contentDescription = "وظیفه برای این روز")
                                }
                            }
                        }
                        if (day.tasks.isEmpty() && day.holiday == null) {
                            item(key = "e" + day.date.formatNumeric(false)) {
                                Text("برای امروز کاری ثبت نشده است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(day.tasks, key = { "a" + it.syncId }) { t ->
                            Box(smoothItem()) {
                                TaskRow(
                                    task = t, today = today, selected = editing?.id == t.id,
                                    onToggle = { state.io { state.repository.setCompleted(t, !t.isCompleted) } },
                                    onOpen = { editing = t },
                                    onDelete = { state.deleteTasksWithUndo(listOf(t)) },
                                    compact = true
                                )
                            }
                        }
                    }
                }
            } else {
            Row(Modifier.padding(horizontal = 28.dp)) {
                listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه").forEachIndexed { i, n ->
                    Text(
                        n, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                        color = if (i == 6) AppTheme.status.holiday else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(bottom = 8.dp)
                    )
                }
            }
            val weeks = MonthLayout.weeks(month.year, month.month)
            Column(Modifier.weight(1f).padding(start = 28.dp, end = 28.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weeks.forEach { week ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEachIndexed { i, day ->
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                if (day != null) {
                                    val d = JalaliDate(month.year, month.month, day)
                                    DayCell(
                                        date = d,
                                        isToday = d == today,
                                        isSelected = d == selected,
                                        isHoliday = i == 6 || PersianHolidays.getHoliday(d.year, d.month, d.day)?.isOfficialHoliday == true,
                                        holidayTitle = PersianHolidays.getHoliday(d.year, d.month, d.day)?.title,
                                        tasks = byDate[d.formatNumeric(false)].orEmpty(),
                                        onClick = { selected = d }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (showYearHolidays) {
            YearHolidaysDialog(today, onOpen = { d ->
                agenda = false; month = JalaliDate(d.year, d.month, 1); selected = d; showYearHolidays = false
            }, onDismiss = { showYearHolidays = false })
        }
        if (showConverter) {
            DateConverterDialog(
                initial = selected,
                today = today,
                onShowInCalendar = { d -> month = JalaliDate(d.year, d.month, 1); selected = d; showConverter = false },
                onDismiss = { showConverter = false }
            )
        }
        val open = editing
        if (open != null) {
            TaskEditor(
                task = open,
                // Capture the task: `editing` is cleared before the background write runs.
                onSave = { edit -> state.io { state.repository.saveEdits(open, edit) }; editing = null },
                onDelete = { state.deleteTasksWithUndo(listOf(open)); editing = null },
                onClose = { editing = null },
                onDuplicate = {
                    val copy = com.example.util.TaskActions.duplicate(open)
                    state.io {
                        val id = state.repository.saveTask(copy)
                        editing = copy.copy(id = id)
                        state.notify("کپی وظیفه ساخته شد")
                    }
                },
                modifier = Modifier.width(420.dp).fillMaxHeight()
            )
        } else {
            DayPanel(state, selected, today, byDate[selected.formatNumeric(false)].orEmpty(), onAdd = {
                editing = TaskEntity(title = "", dueDateJalali = selected.formatNumeric(false))
            }, onOpen = { editing = it })
        }
    }
}

@Composable
private fun DayCell(date: JalaliDate, isToday: Boolean, isSelected: Boolean, isHoliday: Boolean, holidayTitle: String?, tasks: List<TaskEntity>, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isSelected -> scheme.primaryContainer
            hovered -> scheme.surfaceContainerHigh
            // Workload at a glance: more open tasks, a deeper accent tint.
            tasks.any { !it.isCompleted } -> lerp(scheme.surfaceContainerLow, scheme.primary, 0.06f * tasks.count { !it.isCompleted }.coerceAtMost(4))
            else -> scheme.surfaceContainerLow
        },
        modifier = Modifier.fillMaxSize()
            .border(if (isToday) 1.5.dp else 0.dp, if (isToday) scheme.primary else Color.Transparent, RoundedCornerShape(12.dp))
            .hoverable(interaction)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    fa(date.day),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isToday) FontWeight.Black else FontWeight.SemiBold,
                    color = if (isHoliday) AppTheme.status.holiday else if (isSelected) scheme.onPrimaryContainer else scheme.onSurface
                )
                Spacer(Modifier.width(6.dp))
                Text(fa(date.toLocalDate().dayOfMonth), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                val open = tasks.count { !it.isCompleted }
                if (open > 0) Text(fa(open), style = MaterialTheme.typography.labelSmall, color = scheme.onPrimary, modifier = Modifier.background(scheme.primary, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp))
            }
            Spacer(Modifier.height(4.dp))
            // The holiday's name takes one of the three lines, so the cell keeps its height.
            if (holidayTitle != null) {
                Text(holidayTitle, style = MaterialTheme.typography.labelSmall, color = AppTheme.status.holiday, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val shown = if (holidayTitle != null) 2 else 3
            tasks.sortedBy { it.dueTime ?: "99" }.take(shown).forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                    ColorDot(priorityColor(t.priority), 6)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        t.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (t.isCompleted) scheme.onSurfaceVariant.copy(alpha = 0.6f) else scheme.onSurfaceVariant
                    )
                }
            }
            if (tasks.size > shown) Text("+" + fa(tasks.size - shown), style = MaterialTheme.typography.labelSmall, color = scheme.primary)
        }
    }
}

@Composable
private fun DayPanel(state: AppState, date: JalaliDate, today: JalaliDate, tasks: List<TaskEntity>, onAdd: () -> Unit, onOpen: (TaskEntity) -> Unit) {
    val holiday = PersianHolidays.getHoliday(date.year, date.month, date.day)
    Column(Modifier.width(380.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(24.dp)) {
        Text(relativeDateLabel(date, today), style = MaterialTheme.typography.titleLarge)
        Text(fa(date.formatDetailed()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (holiday != null) {
            Spacer(Modifier.height(8.dp))
            Text(holiday.title, style = MaterialTheme.typography.labelLarge, color = AppTheme.status.holiday)
            holiday.description?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("وظیفه برای این روز")
        }
        Spacer(Modifier.height(16.dp))
        val google by state.googleTasks.state.collectAsState()
        google.calendarKey?.let { key ->
            androidx.compose.runtime.key(key) {
                com.example.ui.designsystem.CalendarPanel(date, google.snapshot) {
                    state.googleTasks.editCalendar(key, google.snapshot, it)
                }
            }
        }
        if (tasks.isEmpty()) {
            EmptyState(Icons.Outlined.EventAvailable, "برنامه‌ای ثبت نشده", "روزی آزاد! با دکمه بالا کاری اضافه کنید.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(tasks.sortedWith(compareBy({ it.isCompleted }, { it.dueTime ?: "99" })), key = { it.syncId }) { t ->
                    Box(smoothItem()) {
                        TaskRow(
                            task = t, today = today, selected = false,
                            onToggle = { state.io { state.repository.setCompleted(t, !t.isCompleted) } },
                            onOpen = { onOpen(t) },
                            onDelete = { state.deleteTasksWithUndo(listOf(t)) },
                            compact = true
                        )
                    }
                }
            }
        }
    }
}

/** Official holidays of a year with how far away each is; a click shows the day. */
@Composable
private fun YearHolidaysDialog(today: JalaliDate, onOpen: (JalaliDate) -> Unit, onDismiss: () -> Unit) {
    var year by remember { mutableStateOf(today.year) }
    val holidays = remember(year) { Agenda.yearHolidays(year) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { year-- }, enabled = year > today.year - 10) { Icon(Icons.Outlined.ChevronRight, contentDescription = "سال قبل") }
                Text(fa("تعطیلات رسمی $year"), modifier = Modifier.weight(1f))
                IconButton(onClick = { year++ }, enabled = year < today.year + 10) { Icon(Icons.Outlined.ChevronLeft, contentDescription = "سال بعد") }
            }
        },
        text = {
            Column {
                if (PersianHolidays.isProvisional(year)) {
                    Text(PersianHolidays.PROVISIONAL_NOTE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    items(holidays, key = { it.date.formatNumeric(false) }) { h ->
                        val diff = h.date.toEpochDay() - today.toEpochDay()
                        val past = diff < 0
                        val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(h.date) }.padding(vertical = 8.dp)
                        ) {
                            Text(
                                fa("${h.date.day} ${h.date.getMonthName()}") + " · " + h.date.getDayOfWeekName(),
                                color = if (past) muted else AppTheme.status.holiday,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.width(150.dp)
                            )
                            Text(h.title, color = if (past) muted else MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Text(
                                when { diff == 0L -> "امروز"; diff == 1L -> "فردا"; past -> "گذشته"; else -> fa("$diff روز") },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (past) muted else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}
