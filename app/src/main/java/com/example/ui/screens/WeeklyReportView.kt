package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import com.example.calendar.PersianText
import com.example.ui.components.DayProgressData
import com.example.util.PeriodReport
import com.example.util.ProductivityInsights
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaskPriority
import com.example.ui.TaskViewModel
import com.example.ui.components.WeeklyTaskBarChart
import com.example.ui.theme.*
import com.example.ui.util.*
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
fun WeeklyReportView(
    viewModel: TaskViewModel,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val allTasks by viewModel.allTasks.collectAsState()
    val today by viewModel.today.collectAsState()
    var periodDays by rememberSaveable { mutableIntStateOf(7) }
    val report = remember(allTasks, today, periodDays) { PeriodReport.build(allTasks, today, periodDays) }
    val insights = remember(allTasks, today, periodDays) { ProductivityInsights.build(allTasks, today, periodDays) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val chartDays = remember(report) {
        report.days.mapIndexed { index, day ->
            // Seven days get weekday initials; thirty get the day of month every fifth bar.
            val label = when {
                periodDays <= 7 -> WEEKDAY_INITIALS[day.date.dayOfWeek()]
                index % 5 == 4 || index == report.days.lastIndex -> PersianText.toPersianDigits(day.date.day.toString())
                else -> ""
            }
            DayProgressData(label, day.done, day.total)
        }
    }

    // Category breakdown
    // Categories of the chosen period, like every other figure on the screen.
    val categoryStats = remember(allTasks, today, periodDays) {
        com.example.ui.ReportStats.byCategory(PeriodReport.tasksInPeriod(allTasks, today, periodDays))
    }

    // Priority breakdown
    val priorityStats = remember(allTasks) {
        listOf(
            Triple(TaskPriority.URGENT, allTasks.count { it.priority == TaskPriority.URGENT && !it.isCompleted }, UrgentRed),
            Triple(TaskPriority.HIGH, allTasks.count { it.priority == TaskPriority.HIGH && !it.isCompleted }, HighOrange),
            Triple(TaskPriority.MEDIUM, allTasks.count { it.priority == TaskPriority.MEDIUM && !it.isCompleted }, MediumAmber),
            Triple(TaskPriority.LOW, allTasks.count { it.priority == TaskPriority.LOW && !it.isCompleted }, LowEmerald)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header: one title and the period switch.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("گزارش عملکرد", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(
                    text = PersianText.toPersianDigits("$periodDays روز اخیر تا ${today.formatDetailed()}"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SingleChoiceSegmentedButtonRow {
                listOf(7, 30).forEachIndexed { index, days ->
                    SegmentedButton(
                        selected = periodDays == days,
                        onClick = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            periodDays = days
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        icon = {},
                        modifier = Modifier.testTag("report_period_$days"),
                        label = { Text(PersianText.toPersianDigits("$days روز"), fontSize = 12.sp) }
                    )
                }
            }
            IconButton(
                onClick = {
                    context.shareText(ProductivityInsights.summaryText(report, insights, periodDays, today), "اشتراک‌گذاری گزارش")
                },
                modifier = Modifier.testTag("btn_share_report")
            ) {
                Icon(Icons.Default.Share, contentDescription = "اشتراک‌گذاری گزارش", tint = MaterialTheme.colorScheme.primary)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Key figures
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard(
                label = "انجام‌شده",
                value = PersianText.toPersianDigits("${report.completed} از ${report.planned}"),
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).testTag("report_kpi_done")
            )
            KpiCard(
                label = "نرخ انجام",
                value = report.rate?.let { PersianText.toPersianDigits("$it٪") } ?: "–",
                accent = LowEmerald,
                detail = report.rateChange?.let { change ->
                    when {
                        change > 0 -> PersianText.toPersianDigits("▲ $change٪ نسبت به دوره قبل")
                        change < 0 -> PersianText.toPersianDigits("▼ ${-change}٪ نسبت به دوره قبل")
                        else -> "بدون تغییر"
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard(
                label = "زنجیره روزهای فعال",
                value = PersianText.toPersianDigits("${report.streak} روز"),
                accent = MediumAmber,
                modifier = Modifier.weight(1f).testTag("report_kpi_streak")
            )
            KpiCard(
                label = "عقب‌افتاده",
                value = PersianText.toPersianDigits(report.overdue.toString()),
                accent = if (report.overdue > 0) MaterialTheme.colorScheme.error else LowEmerald,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        WeeklyTaskBarChart(
            daysData = chartDays,
            title = PersianText.toPersianDigits("انجام وظایف در $periodDays روز اخیر")
        )

        // One factual line instead of generic advice.
        val insight = when {
            report.planned == 0 -> "در این بازه وظیفه‌ای ثبت نشده است."
            report.bestWeekday != null -> "پربارترین روز شما در این بازه: ${report.bestWeekday}" +
                (if (report.overdue > 0) PersianText.toPersianDigits("، ${report.overdue} وظیفه عقب‌افتاده منتظر شماست.") else "")
            else -> "هنوز وظیفه‌ای در این بازه انجام نشده است."
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = insight,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().testTag("report_insight")
        )

        if (insights.onTimeRate != null || insights.bestSlot != null) {
            Spacer(modifier = Modifier.height(16.dp))
            HabitsCard(insights)
        }

        // Category Breakdown Card
        if (categoryStats.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = PersianText.toPersianDigits("بر اساس دسته‌بندی ($periodDays روز اخیر)"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    categoryStats.forEach { (catName, done, total) ->
                        val ratio = if (total > 0) done.toFloat() / total.toFloat() else 0f
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(catName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(com.example.calendar.PersianText.toPersianDigits("$done از $total انجام شده (${(ratio * 100).toInt()}٪)"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            AnimatedProgressBar(
                                progress = ratio,
                                modifier = Modifier.fillMaxWidth(),
                                height = 7.dp,
                                color = when (catName) {
                                    "کاری" -> CategoryWork
                                    "شخصی" -> CategoryPersonal
                                    "تحصیلی" -> CategoryStudy
                                    "خرید" -> CategoryShopping
                                    "سلامت" -> CategoryHealth
                                    else -> CategoryGeneral
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Priority Breakdown Card
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.weekly_report_view_09),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    priorityStats.forEach { (priority, count, color) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = color.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .pressScaleEffect(0.94f)
                                .clickable { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AnimatedNumberCounter(
                                    targetValue = count,
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    textColor = color
                                )
                                Text(
                                    text = priority.titleFa,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = color
                                )
                            }
                        }
                    }
                }
            }
        }

        // Productivity heatmap (moved here from the assistant screen: it is a report, not AI).
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            com.example.ui.components.ProductivityHeatmap(allTasks = allTasks, scrollable = false)
        }

        Spacer(modifier = Modifier.height(72.dp))
    }
}

private val WEEKDAY_INITIALS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

@Composable
private fun KpiCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier, detail: String? = null) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** On-time rate and the parts of the day when tasks get done. */
@Composable
private fun HabitsCard(insights: ProductivityInsights.Insights) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("report_habits")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("عادت‌های کاری", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            insights.onTimeRate?.let { rate ->
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        PersianText.toPersianDigits("$rate٪"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (rate >= 70) LowEmerald else MediumAmber,
                        modifier = Modifier.testTag("report_on_time")
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("انجام به‌موقع", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            PersianText.toPersianDigits("${insights.onTime} به‌موقع · ${insights.late} با تأخیر"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (insights.bestSlot != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "پربازده‌ترین زمان: ${insights.bestSlot.titleFa}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("report_best_slot")
                )
                Spacer(Modifier.height(8.dp))
                val max = insights.slots.values.max().coerceAtLeast(1)
                insights.slots.forEach { (slot, count) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Text(slot.titleFa, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(36.dp))
                        Text(
                            slot.hoursFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(56.dp)
                        )
                        AnimatedProgressBar(
                            progress = count.toFloat() / max,
                            modifier = Modifier.weight(1f),
                            height = 8.dp,
                            color = if (slot == insights.bestSlot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            PersianText.toPersianDigits(count.toString()),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.width(28.dp).padding(start = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
