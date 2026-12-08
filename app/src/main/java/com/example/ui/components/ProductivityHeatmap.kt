package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.PersianText
import com.example.data.TaskEntity
import com.example.ui.components.heatmap.CellInspectorCard
import com.example.ui.components.heatmap.HeatmapCalculator
import com.example.ui.components.heatmap.HeatmapEmptyCard
import com.example.ui.components.heatmap.HeatmapFilter
import com.example.ui.components.heatmap.HeatmapLegend
import com.example.ui.components.heatmap.HeatmapMatrixGrid
import com.example.ui.components.heatmap.PeakPerformanceHeader
import com.example.ui.components.heatmap.SchedulingTipCard
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Week × time-of-day heatmap of the user's tasks, placed by due date and due time.
 * All numbers come from [HeatmapCalculator]; nothing is simulated.
 */
@Composable
fun ProductivityHeatmap(
    allTasks: List<TaskEntity>,
    onTaskClick: ((TaskEntity) -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** False when placed inside a screen that already scrolls (the report). */
    scrollable: Boolean = true
) {
    var filter by rememberSaveable { mutableStateOf(HeatmapFilter.ALL) }
    // Selection is stored as a cell key so it survives recomposition with new task lists.
    var selectedKey by rememberSaveable { mutableStateOf<Int?>(null) }

    val summary = remember(allTasks, filter) { HeatmapCalculator.build(allTasks, filter) }
    val selectedCell = (selectedKey ?: summary.cells.filter { it.totalCount > 0 }.maxByOrNull { it.totalCount }?.key)
        ?.let(summary::cell)

    Column(
        modifier = (if (scrollable) modifier.fillMaxSize().verticalScroll(rememberScrollState()) else modifier.fillMaxWidth()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val insights = summary.insights
        if (insights != null) {
            PeakPerformanceHeader(insights = insights, modifier = Modifier.fillMaxWidth())
        } else {
            HeatmapEmptyCard(unplacedCount = summary.unplacedCount, modifier = Modifier.fillMaxWidth())
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.productivity_heatmap_01),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            HeatmapFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = {
                        Text(
                            text = option.titleFa,
                            fontSize = 11.sp,
                            fontWeight = if (filter == option) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = com.example.ui.theme.AppTheme.glass.rim,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                MatrixHeader(placed = summary.placedCount, unplaced = summary.unplacedCount)
                Spacer(modifier = Modifier.height(16.dp))
                HeatmapMatrixGrid(
                    summary = summary,
                    selectedKey = selectedCell?.key,
                    onCellClick = { selectedKey = it.key }
                )
                Spacer(modifier = Modifier.height(14.dp))
                HeatmapLegend(modifier = Modifier.fillMaxWidth())
            }
        }

        AnimatedVisibility(
            visible = selectedCell != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            selectedCell?.let { cell ->
                CellInspectorCard(cell = cell, onTaskClick = onTaskClick, modifier = Modifier.fillMaxWidth())
            }
        }

        if (insights != null) {
            SchedulingTipCard(insights = insights, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun MatrixHeader(placed: Int, unplaced: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.productivity_heatmap_02), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
                text = PersianText.toPersianDigits(
                    if (unplaced > 0) stringResource(R.string.productivity_heatmap_04, placed, unplaced)
                    else stringResource(R.string.productivity_heatmap_05, placed)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
            Text(
                text = com.example.calendar.PersianText.toPersianDigits(stringResource(R.string.productivity_heatmap_03)),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
