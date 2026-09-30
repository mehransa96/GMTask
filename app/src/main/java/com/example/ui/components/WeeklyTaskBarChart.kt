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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LowEmerald
import com.example.ui.util.pressScaleEffect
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
    modifier: Modifier = Modifier
) {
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
                text = stringResource(R.string.weekly_task_bar_chart_01),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                daysData.forEach { day ->
                    val ratio = if (day.totalCount > 0) day.completedCount.toFloat() / maxTasks else 0f
                    val totalRatio = if (maxTasks > 0) day.totalCount.toFloat() / maxTasks else 0f

                    val animatedCompletionHeight by animateFloatAsState(
                        targetValue = ratio,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "barHeight"
                    )

                    val isAllDone = day.completedCount == day.totalCount && day.totalCount > 0
                    val barBrush = if (isAllDone) {
                        Brush.verticalGradient(
                            colors = listOf(LowEmerald, Color(0xFF00C853))
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(36.dp)
                            .pressScaleEffect(pressedScale = 0.93f)
                    ) {
                        Text(
                            text = PersianText.toPersianDigits("${day.completedCount}/${day.totalCount}"),
                            fontSize = 10.sp,
                            fontWeight = if (day.completedCount > 0) FontWeight.Bold else FontWeight.Normal,
                            color = if (isAllDone) LowEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(100.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            // Completed fill
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animatedCompletionHeight.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(barBrush)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = day.dayName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
