package com.example.ui.components

import com.example.calendar.PersianText

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LowEmerald
import androidx.compose.ui.res.stringResource
import com.example.R

data class DayProgressData(
    val dayName: String,
    val completedCount: Int,
    val totalCount: Int
)

@Composable
fun WeeklyTaskBarChart(
    daysData: List<DayProgressData>,
    modifier: Modifier = Modifier,
    title: String? = null
) {
    // Seven bars get their counts; thirty narrow bars only their labels.
    val dense = daysData.size > 10
    val maxTasks = (daysData.maxOfOrNull { it.totalCount } ?: 1).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title ?: stringResource(R.string.weekly_task_bar_chart_01),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                horizontalArrangement = Arrangement.spacedBy(if (dense) 2.dp else 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                daysData.forEachIndexed { index, day ->
                    // Planned bar (all tasks of the day, relative to the busiest day) with the
                    // done part filled in; an empty day still shows a faint track.
                    val plannedRatio = day.totalCount.toFloat() / maxTasks
                    val doneRatio = if (day.totalCount > 0) day.completedCount.toFloat() / day.totalCount else 0f
                    val animatedPlanned by animateFloatAsState(
                        targetValue = plannedRatio,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                        label = "plannedHeight"
                    )
                    val animatedDone by animateFloatAsState(
                        targetValue = doneRatio,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                        label = "doneHeight"
                    )
                    val isToday = index == daysData.lastIndex
                    val isAllDone = day.completedCount == day.totalCount && day.totalCount > 0
                    val doneColor = if (isAllDone) LowEmerald else MaterialTheme.colorScheme.primary

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = when {
                                dense -> ""
                                day.totalCount == 0 -> "–"
                                else -> PersianText.toPersianDigits("${day.completedCount}/${day.totalCount}")
                            },
                            fontSize = 10.sp,
                            maxLines = 1,
                            fontWeight = if (day.completedCount > 0) FontWeight.Bold else FontWeight.Normal,
                            color = if (isAllDone) LowEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (dense) 0.85f else 0.6f)
                                .height(100.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (day.totalCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(animatedPlanned.coerceIn(0.06f, 1f))
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(animatedDone.coerceIn(0f, 1f))
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(doneColor)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = day.dayName,
                            fontSize = if (dense) 9.sp else 11.sp,
                            maxLines = 1,
                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendItem(MaterialTheme.colorScheme.primary, "انجام‌شده")
                LegendItem(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), "برنامه‌ریزی‌شده")
                LegendItem(LowEmerald, "همه انجام شد")
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
