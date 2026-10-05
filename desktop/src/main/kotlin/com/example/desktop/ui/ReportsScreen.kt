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
import com.example.util.PeriodReport
import com.example.util.ProductivityInsights
import com.example.util.DailyGoal
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Composable
fun ReportsScreen(state: AppState) {
    val tasks by state.repository.tasks.collectAsState()
    val today = remember { JalaliCalendar.now() }
    var periodDays by remember { mutableStateOf(7) }
    // Same figures as the phone (shared PeriodReport).
    val report = remember(tasks, periodDays) { PeriodReport.build(tasks, today, periodDays) }
    val insights = remember(tasks, periodDays) { ProductivityInsights.build(tasks, today, periodDays) }
    val goal = remember(tasks, periodDays, state.dailyGoal) { DailyGoal.status(tasks, today, state.dailyGoal, periodDays) }
    val clipboard = LocalClipboardManager.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader("گزارش عملکرد", fa("$periodDays روز اخیر تا ") + fa(today.formatDetailed())) {
            SingleChoiceSegmentedButtonRow {
                listOf(7, 30, 90).forEachIndexed { i, d ->
                    SegmentedButton(periodDays == d, { periodDays = d }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(fa("$d روز")) }
                }
            }
            OutlinedButton(onClick = {
                clipboard.setText(AnnotatedString(ProductivityInsights.summaryText(report, insights, periodDays, today)))
                state.notify("خلاصه گزارش کپی شد")
            }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("کپی خلاصه")
            }
        }
        Row(Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatCard("انجام‌شده", fa("${report.completed} از ${report.planned}"), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            StatCard(
                "نرخ انجام", report.rate?.let { fa("$it٪") } ?: "–", MaterialTheme.colorScheme.primary, Modifier.weight(1f),
                detail = report.rateChange?.let { c -> if (c > 0) fa("▲ $c٪ نسبت به دوره قبل") else if (c < 0) fa("▼ ${-c}٪ نسبت به دوره قبل") else "بدون تغییر" }
            )
            StatCard("زنجیره روزهای فعال", fa("${report.streak} روز"), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f),
                detail = report.bestWeekday?.let { "پربارترین روز: $it" })
            StatCard("عقب‌افتاده", fa(report.overdue), MaterialTheme.colorScheme.error, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(fa("انجام وظایف در $periodDays روز اخیر"), Modifier.weight(3f)) {
                PeriodBars(report.days, today)
            }
            SectionCard("بر اساس اولویت", Modifier.weight(2f)) {
                val open = tasks.filter { !it.isCompleted }
                TaskPriority.entries.sortedByDescending { it.level }.forEach { p ->
                    BreakdownRow(p.titleFa, open.count { it.priority == p }, open.size.coerceAtLeast(1), priorityColor(p))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionCard("هدف روزانه", Modifier.padding(horizontal = 28.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        fa(if (goal.metToday) "امروز ${goal.doneToday} کار؛ به هدف رسیدید" else "امروز ${goal.doneToday} از ${goal.goal} کار"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (goal.metToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        fa("زنجیره هدف: ${goal.streak} روز · در $periodDays روز اخیر ${goal.daysMet} روز به هدف رسیدید"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { state.chooseDailyGoal(goal.goal - 1) }, enabled = goal.goal > DailyGoal.RANGE.first) { Text("−") }
                Text(fa(goal.goal), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp))
                OutlinedButton(onClick = { state.chooseDailyGoal(goal.goal + 1) }, enabled = goal.goal < DailyGoal.RANGE.last) { Text("+") }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(4.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(goal.progress).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
            }
        }
        if (insights.onTimeRate != null || insights.bestSlot != null) {
            Spacer(Modifier.height(16.dp))
            Row(Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatCard(
                    "انجام به‌موقع", insights.onTimeRate?.let { fa("$it٪") } ?: "–", MaterialTheme.colorScheme.primary, Modifier.weight(2f),
                    detail = fa("${insights.onTime} به‌موقع · ${insights.late} با تأخیر")
                )
                SectionCard(
                    "پربازده‌ترین زمان" + (insights.bestSlot?.let { ": " + it.titleFa } ?: ""),
                    Modifier.weight(3f)
                ) {
                    val max = insights.slots.values.max().coerceAtLeast(1)
                    insights.slots.forEach { (slot, count) ->
                        BreakdownRow("${slot.titleFa} (${slot.hoursFa})", count, max, MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionCard("بر اساس دسته (وظایف باز)", Modifier.padding(start = 28.dp, end = 28.dp, bottom = 28.dp).fillMaxWidth()) {
            val open = tasks.filter { !it.isCompleted }
            // Built-in categories plus custom ones from the phone (only built-ins were listed before).
            TaskFilters.categoryNames(tasks).forEach { name ->
                val color = MaterialTheme.colorScheme.primary
                BreakdownRow(name, open.count { it.category == name }, open.size.coerceAtLeast(1), color)
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, accent: Color, modifier: Modifier, detail: String? = null) {
    SectionCard(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
        if (detail != null) Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PeriodBars(days: List<PeriodReport.Day>, today: JalaliDate) {
    val max = (days.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1)
    val dense = days.size > 10
    Row(Modifier.fillMaxWidth().height(220.dp), horizontalArrangement = Arrangement.spacedBy(if (dense) 4.dp else 12.dp), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { index, d ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (!dense) Text(fa("${d.done}/${d.total}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth(if (dense) 0.9f else 0.6f).weight(1f, fill = false).fillMaxHeight(0.8f), contentAlignment = Alignment.BottomCenter) {
                    // Track for the total, filled part for completed.
                    Box(Modifier.fillMaxWidth().fillMaxHeight(d.total.toFloat() / max).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp)))
                    if (d.total > 0) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(d.done.toFloat() / max).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)))
                    }
                }
                Spacer(Modifier.height(6.dp))
                val label = when {
                    d.date == today -> "امروز"
                    !dense -> d.date.getDayOfWeekName()
                    index % 5 == 4 -> fa(d.date.day)
                    else -> ""
                }
                Text(
                    label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1,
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
