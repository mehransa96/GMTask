package com.example.ui.components.heatmap

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.ui.theme.LowEmerald
import com.example.ui.theme.MediumAmber
import com.example.ui.theme.UrgentRed
import androidx.compose.ui.res.stringResource
import com.example.R

private fun fa(n: Int) = PersianText.toPersianDigits(n.toString())

/** Golden hours, most productive day and completion rate. */
@Composable
internal fun PeakPerformanceHeader(insights: PeakInsights, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column {
                        Text(stringResource(R.string.heatmap_cards_01), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = stringResource(R.string.heatmap_cards_02),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 10.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MediumAmber.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, MediumAmber.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = MediumAmber, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.heatmap_cards_07, fa(insights.completionPercent)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MediumAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HighlightTile(
                    icon = { Icon(Icons.Default.AccessTime, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp)) },
                    label = stringResource(R.string.heatmap_cards_08),
                    value = insights.peakSlot.rangeFa,
                    valueColor = MaterialTheme.colorScheme.primary,
                    caption = insights.peakSlot.titleFa,
                    modifier = Modifier.weight(1f)
                )
                HighlightTile(
                    icon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = LowEmerald, modifier = Modifier.size(14.dp)) },
                    label = stringResource(R.string.heatmap_cards_09),
                    value = insights.peakDay.nameFa,
                    valueColor = LowEmerald,
                    caption = "${fa(insights.peakDayCompleted)} کار انجام‌شده",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HighlightTile(
    icon: @Composable () -> Unit,
    label: String,
    value: String,
    valueColor: Color,
    caption: String,
    modifier: Modifier = Modifier
) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                icon()
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = valueColor)
            Text(caption, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Shown instead of insights until at least one task has a date and a time inside the grid. */
@Composable
internal fun HeatmapEmptyCard(unplacedCount: Int, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        border = com.example.ui.theme.AppTheme.glass.rim,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.heatmap_cards_03), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = buildString {
                        append(com.example.calendar.PersianText.toPersianDigits(stringResource(R.string.heatmap_cards_15)))
                        if (unplacedCount > 0) append(stringResource(R.string.heatmap_cards_16, fa(unplacedCount)))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Details of the tapped cell. */
@Composable
internal fun CellInspectorCard(
    cell: HeatmapCell,
    onTaskClick: ((TaskEntity) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val (statusBadge, badgeColor) = when {
        cell.isPeak -> stringResource(R.string.heatmap_cards_17) to MaterialTheme.colorScheme.tertiary
        cell.intensity >= 3 -> stringResource(R.string.heatmap_cards_18) to MaterialTheme.colorScheme.primary
        cell.intensity >= 1 -> stringResource(R.string.heatmap_cards_19) to LowEmerald
        else -> stringResource(R.string.heatmap_cards_20) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${HeatmapCalculator.DAYS[cell.dayIndex].nameFa} • ${cell.slot.rangeFa}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.heatmap_cards_10, cell.slot.titleFa),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = statusBadge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CellStatItem(
                    label = stringResource(R.string.heatmap_cards_11),
                    value = fa(cell.totalCount),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f)
                )
                CellStatItem(
                    label = stringResource(R.string.heatmap_cards_12),
                    value = fa(cell.completedCount),
                    containerColor = LowEmerald.copy(alpha = 0.12f),
                    textColor = LowEmerald,
                    modifier = Modifier.weight(1f)
                )
                val hasHigh = cell.highPriorityCount > 0
                CellStatItem(
                    label = stringResource(R.string.heatmap_cards_13),
                    value = fa(cell.highPriorityCount),
                    containerColor = if (hasHigh) UrgentRed.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    textColor = if (hasHigh) UrgentRed else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            if (cell.tasks.isEmpty()) {
                Text(
                    text = stringResource(R.string.heatmap_cards_04),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            } else {
                Text(
                    text = stringResource(R.string.heatmap_cards_05),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cell.tasks.take(MAX_LISTED_TASKS).forEach { task -> InspectorTaskRow(task, onTaskClick) }
                    if (cell.tasks.size > MAX_LISTED_TASKS) {
                        Text(
                            text = stringResource(R.string.heatmap_cards_14, fa(cell.tasks.size - MAX_LISTED_TASKS)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorTaskRow(task: TaskEntity, onTaskClick: ((TaskEntity) -> Unit)?) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth().clickable(enabled = onTaskClick != null) { onTaskClick?.invoke(task) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (task.isCompleted) stringResource(R.string.heatmap_cards_21) else stringResource(R.string.heatmap_cards_22),
                tint = if (task.isCompleted) LowEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = task.dueTime?.let { "ساعت ${PersianText.toPersianDigits(it)}" } ?: task.category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun CellStatItem(
    label: String,
    value: String,
    containerColor: Color,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(shape = RoundedCornerShape(8.dp), color = containerColor, modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = textColor)
            Text(text = label, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = textColor.copy(alpha = 0.8f))
        }
    }
}

/** A scheduling tip derived from [insights]; computed on device, not by an AI model. */
@Composable
internal fun SchedulingTipCard(insights: PeakInsights, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = com.example.ui.theme.AppTheme.glass.rim,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f), modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.heatmap_cards_06), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = schedulingTip(insights),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp,
                    fontSize = 11.sp
                )
            }
        }
    }
}

internal fun schedulingTip(insights: PeakInsights): String = buildString {
    append("بیشتر وظایف شما در بازه «${insights.peakSlot.rangeFa}» قرار دارند")
    if (insights.peakDayCompleted > 0) {
        append(" و در روز «${insights.peakDay.nameFa}» بیشترین کار را انجام داده‌اید")
    }
    append(". ")
    append(
        if (insights.completionPercent < 50) {
            "کمتر از نیمی از وظایف زمان‌دار انجام شده‌اند؛ کارهای کمتری را در بازه‌های شلوغ برنامه‌ریزی کنید."
        } else {
            "کارهای سنگین و فوری را در همین بازه قرار دهید و کارهای سبک‌تر را به بازه‌های خلوت‌تر منتقل کنید."
        }
    )
}

private const val MAX_LISTED_TASKS = 4
