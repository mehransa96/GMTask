package com.example.ui.screens.calendar

import com.example.ui.util.smoothItem
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.ui.components.TaskItemCard
import com.example.util.Agenda

/** Days to look ahead in the agenda. */
internal const val AGENDA_DAYS = 30

/**
 * The calendar as a list: today and every coming day that holds a task or an official holiday,
 * each with its tasks (open first, by time).
 */
@Composable
internal fun AgendaList(
    days: List<Agenda.Day>,
    today: JalaliDate,
    onToggle: (TaskEntity, Boolean) -> Unit,
    onEdit: (TaskEntity) -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onAddTask: (JalaliDate) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = modifier.fillMaxSize().testTag("calendar_agenda")
    ) {
        days.forEach { day ->
            item(key = "agenda_${day.date.formatNumeric(false)}") {
                AgendaDayHeader(day, today, onAdd = { onAddTask(day.date) })
            }
            if (day.tasks.isEmpty() && day.holiday == null) {
                item(key = "agenda_free_${day.date.formatNumeric(false)}") {
                    Text(
                        "برای امروز کاری ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            items(day.tasks, key = { "agenda_task_${it.id}" }) { task ->
                TaskItemCard(
                    task = task,
                    onToggleCompleted = { onToggle(task, it) },
                    onClick = { onEdit(task) },
                    onDelete = { onDelete(task) },
                    modifier = smoothItem()
                )
            }
        }
        item(key = "agenda_end") {
            Text(
                PersianText.toPersianDigits("نمایش $AGENDA_DAYS روز آینده"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun AgendaDayHeader(day: Agenda.Day, today: JalaliDate, onAdd: () -> Unit) {
    val isHoliday = day.holiday != null || day.date.dayOfWeek() == 6
    val accent = when {
        day.date == today -> MaterialTheme.colorScheme.primary
        isHoliday -> HolidayColor
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("agenda_day_${day.date.formatNumeric(false)}")
    ) {
        Text(
            Agenda.dayLabelFa(day.date, today),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.width(6.dp))
        Text(
            PersianText.toPersianDigits("${day.date.day} ${day.date.getMonthName()}"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (day.tasks.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.12f)) {
                Text(
                    PersianText.toPersianDigits("${day.tasks.count { !it.isCompleted }}/${day.tasks.size}"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
        day.holiday?.let { holiday ->
            Spacer(Modifier.width(6.dp))
            Text(
                holiday.title,
                style = MaterialTheme.typography.labelSmall,
                color = HolidayColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } ?: Spacer(Modifier.weight(1f))
        IconButton(onClick = onAdd, modifier = Modifier.size(32.dp).testTag("agenda_add_${day.date.formatNumeric(false)}")) {
            Icon(Icons.Default.Add, contentDescription = "افزودن وظیفه برای این روز", modifier = Modifier.size(18.dp))
        }
    }
}
