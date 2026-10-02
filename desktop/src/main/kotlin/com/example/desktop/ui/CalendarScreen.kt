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
import com.example.ui.theme.AppTheme

@Composable
fun CalendarScreen(state: AppState) {
    val tasks by state.repository.tasks.collectAsState()
    val today = remember { JalaliCalendar.now() }
    var month by remember { mutableStateOf(JalaliDate(today.year, today.month, 1)) }
    var selected by remember { mutableStateOf(today) }
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    val byDate = remember(tasks) { tasks.groupBy { it.dueDateJalali } }
    var showConverter by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            val nextHoliday = remember(today) { PersianHolidays.nextHoliday(today) }
            ScreenHeader(
                title = "${month.getMonthName()} ${fa(month.year)}",
                subtitle = DateConverter.gregorianSpanOfJalaliMonth(month.year, month.month) +
                    (nextHoliday?.let { (d, info) -> fa(" · تعطیلی بعدی: ${d.day} ${d.getMonthName()} (${info.title})") } ?: "")
            ) {
                OutlinedButton(onClick = { showConverter = true }) { Text("تبدیل تاریخ") }
                OutlinedButton(onClick = { month = JalaliDate(today.year, today.month, 1); selected = today }) { Text("امروز") }
                IconButton(onClick = { month = month.plusMonths(-1) }) { Icon(Icons.Outlined.ChevronRight, contentDescription = "ماه قبل") }
                IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Outlined.ChevronLeft, contentDescription = "ماه بعد") }
            }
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
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
            isHoliday -> AppTheme.status.holiday.copy(alpha = 0.06f)
            else -> scheme.surface
        },
        modifier = Modifier.fillMaxSize()
            .border(if (isToday) 2.dp else 1.dp, if (isToday) scheme.primary else scheme.outlineVariant, RoundedCornerShape(12.dp))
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
        if (tasks.isEmpty()) {
            EmptyState(Icons.Outlined.EventAvailable, "برنامه‌ای ثبت نشده", "روزی آزاد! با دکمه بالا کاری اضافه کنید.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(tasks.sortedWith(compareBy({ it.isCompleted }, { it.dueTime ?: "99" })), key = { it.syncId }) { t ->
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
