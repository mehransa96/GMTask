package com.example.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.desktop.AppState

/** Figures for the report screen (pure, unit tested). */
object ReportMath {
    data class Day(val date: JalaliDate, val total: Int, val done: Int)
    data class Summary(val weekTotal: Int, val weekDone: Int, val overdue: Int, val openTotal: Int) {
        val rate: Int get() = if (weekTotal == 0) 0 else weekDone * 100 / weekTotal
    }

    fun lastSevenDays(tasks: List<TaskEntity>, today: JalaliDate): List<Day> = (6 downTo 0).map { back ->
        val d = today.plusDays(-back)
        val key = d.formatNumeric(false)
        val onDay = tasks.filter { it.dueDateJalali == key }
        Day(d, onDay.size, onDay.count { it.isCompleted })
    }

    fun summary(tasks: List<TaskEntity>, today: JalaliDate): Summary {
        val days = lastSevenDays(tasks, today)
        return Summary(
            weekTotal = days.sumOf { it.total },
            weekDone = days.sumOf { it.done },
            overdue = tasks.count { isOverdue(it, today) },
            openTotal = tasks.count { !it.isCompleted }
        )
    }
}

@Composable
fun ReportsScreen(state: AppState) {
    val tasks by state.repository.tasks.collectAsState()
    val today = remember { JalaliCalendar.now() }
    val summary = remember(tasks) { ReportMath.summary(tasks, today) }
    val days = remember(tasks) { ReportMath.lastSevenDays(tasks, today) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader("گزارش عملکرد", "هفت روز اخیر تا " + fa(today.formatDetailed()))
        Row(Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatCard("وظایف هفته", fa(summary.weekTotal), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            StatCard("انجام‌شده", fa(summary.weekDone), Color(0xFF059669), Modifier.weight(1f))
            StatCard("نرخ موفقیت", fa("${summary.rate}٪"), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            StatCard("عقب‌افتاده", fa(summary.overdue), MaterialTheme.colorScheme.error, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard("انجام وظایف در ۷ روز اخیر", Modifier.weight(3f)) {
                WeekBars(days, today)
            }
            SectionCard("بر اساس اولویت", Modifier.weight(2f)) {
                val open = tasks.filter { !it.isCompleted }
                TaskPriority.entries.sortedByDescending { it.level }.forEach { p ->
                    BreakdownRow(p.titleFa, open.count { it.priority == p }, open.size.coerceAtLeast(1), priorityColor(p))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionCard("بر اساس دسته (وظایف باز)", Modifier.padding(start = 28.dp, end = 28.dp, bottom = 28.dp).fillMaxWidth()) {
            val open = tasks.filter { !it.isCompleted }
            TaskCategories.ALL_CATEGORIES.forEach { c ->
                BreakdownRow(c.titleFa, open.count { it.category == c.titleFa }, open.size.coerceAtLeast(1), c.color)
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, accent: Color, modifier: Modifier) {
    SectionCard(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.displaySmall, color = accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WeekBars(days: List<ReportMath.Day>, today: JalaliDate) {
    val max = (days.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(220.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
        days.forEach { d ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text(fa("${d.done}/${d.total}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.width(36.dp).weight(1f, fill = false).fillMaxHeight(0.8f), contentAlignment = Alignment.BottomCenter) {
                    // Track for the total, filled part for completed.
                    Box(Modifier.fillMaxWidth().fillMaxHeight(d.total.toFloat() / max).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)))
                    if (d.total > 0) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(d.done.toFloat() / max).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (d.date == today) "امروز" else d.date.getDayOfWeekName(),
                    style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                    fontWeight = if (d.date == today) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun BreakdownRow(label: String, count: Int, total: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(110.dp))
        Box(Modifier.weight(1f).height(10.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(5.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / total).background(color, RoundedCornerShape(5.dp)))
        }
        Text(fa(count), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
    }
}
