package com.example.ui.components.heatmap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.PersianText

import androidx.compose.ui.res.stringResource
import com.example.R

/** Day rows × time-slot columns. */
@Composable
internal fun HeatmapMatrixGrid(
    summary: HeatmapSummary,
    selectedKey: Int?,
    onCellClick: (HeatmapCell) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.width(DAY_LABEL_WIDTH)) {
                Text(
                    text = stringResource(R.string.heatmap_grid_01),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
            HeatmapCalculator.SLOTS.forEach { slot ->
                Box(modifier = Modifier.weight(1f).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = slot.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        summary.rows.forEachIndexed { dayIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(DAY_LABEL_WIDTH).padding(end = 4.dp), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = HeatmapCalculator.DAYS[dayIndex].nameFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                row.forEach { cell ->
                    Box(modifier = Modifier.weight(1f).aspectRatio(1.1f).padding(2.dp)) {
                        HeatmapCellView(cell = cell, isSelected = cell.key == selectedKey, onClick = { onCellClick(cell) })
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapCellView(cell: HeatmapCell, isSelected: Boolean, onClick: () -> Unit) {
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        cell.isPeak -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    }
    val borderWidth = when {
        isSelected -> 2.dp
        cell.isPeak -> 1.5.dp
        else -> 0.5.dp
    }
    val description = cellDescription(cell)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = heatmapColor(cell.intensity, cell.isPeak),
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = description
                selected = isSelected
            }
            .testTag("heatmap_cell_${cell.dayIndex}_${cell.slot.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (cell.totalCount > 0) {
                Text(
                    text = PersianText.toPersianDigits(cell.totalCount.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = if (cell.isPeak) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (cell.intensity >= 3) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
            if (cell.isPeak) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }
        }
    }
}

private fun cellDescription(cell: HeatmapCell): String {
    val day = HeatmapCalculator.DAYS[cell.dayIndex].nameFa
    val counts = if (cell.totalCount == 0) {
        "بدون وظیفه"
    } else {
        PersianText.toPersianDigits("${cell.totalCount} وظیفه، ${cell.completedCount} انجام‌شده")
    }
    val peak = if (cell.isPeak) "، اوج فعالیت" else ""
    return "$day، ${cell.slot.rangeFa}: $counts$peak"
}

/**
 * Sequential single-hue scale in the theme's primary colour, from empty (0) to busiest (4);
 * the weekly peak uses the tertiary accent so it stands out in every theme.
 */
@Composable
internal fun heatmapColor(intensity: Int, isPeak: Boolean): Color {
    val scheme = MaterialTheme.colorScheme
    return when (intensity) {
        0 -> scheme.surfaceContainerHigh
        1 -> scheme.primary.copy(alpha = 0.22f)
        2 -> scheme.primary.copy(alpha = 0.45f)
        3 -> scheme.primary.copy(alpha = 0.72f)
        4 -> if (isPeak) scheme.tertiary else scheme.primary
        else -> Color.Transparent
    }
}

@Composable
internal fun HeatmapLegend(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.heatmap_grid_02),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.heatmap_grid_03), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
            for (level in 0..4) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = heatmapColor(level, isPeak = level == 4),
                    modifier = Modifier.size(width = 16.dp, height = 12.dp)
                ) {}
            }
            Text(
                text = stringResource(R.string.heatmap_grid_04),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            )
        }
    }
}

private val DAY_LABEL_WIDTH = 42.dp
