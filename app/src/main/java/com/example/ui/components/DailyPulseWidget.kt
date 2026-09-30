package com.example.ui.components

import com.example.ui.util.rememberReducedMotion
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.DailyPulse
import com.example.ai.DailyPulseUrgency
import com.example.ui.theme.HighOrange
import com.example.ui.theme.LowEmerald
import com.example.ui.theme.UrgentRed
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
fun DailyPulseWidget(
    dailyPulse: DailyPulse?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDeadlineClick: (Long) -> Unit,
    onAddNewTask: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }

    // Pulse animation for AI sparkle
    // Decorative motion stops when the system has animations turned off.
    val reducedMotion = rememberReducedMotion()
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_transition")
    val pulseAlphaAnimated by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val pulseAlpha = if (reducedMotion) 1f else pulseAlphaAnimated

    val refreshRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "refresh_rotation"
    )

    val urgency = dailyPulse?.urgencyStatus ?: DailyPulseUrgency.ON_TRACK
    val primaryAccent = when (urgency) {
        DailyPulseUrgency.ALL_DONE -> LowEmerald
        DailyPulseUrgency.BEHIND -> UrgentRed
        DailyPulseUrgency.BUSY -> HighOrange
        DailyPulseUrgency.FREE -> MaterialTheme.colorScheme.tertiary
        DailyPulseUrgency.ON_TRACK -> MaterialTheme.colorScheme.primary
    }

    val headerSummary = remember(dailyPulse, isLoading) {
        if (isLoading) "در حال پردازش هوشمند وظایف امروز..."
        else dailyPulse?.summaryText?.let(com.example.calendar.PersianText::toPersianDigits) ?: "پیشرفت روزانه در وضعیت مطلوب قرار دارد"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.22f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("widget_daily_pulse")
            .clip(RoundedCornerShape(14.dp))
            .clickable { isExpanded = !isExpanded }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = 0.07f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            // Slim Compact Bar (Always Visible - ~42dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left Icon + Text Insight
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                isLoading -> Icons.Default.Sync
                                urgency == DailyPulseUrgency.ALL_DONE -> Icons.Default.CheckCircle
                                urgency == DailyPulseUrgency.BEHIND -> Icons.Default.WarningAmber
                                urgency == DailyPulseUrgency.BUSY -> Icons.Default.ElectricBolt
                                else -> Icons.Default.AutoAwesome
                            },
                            contentDescription = stringResource(R.string.daily_pulse_widget_03),
                            tint = primaryAccent.copy(alpha = if (isLoading) 1f else pulseAlpha),
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(if (isLoading) refreshRotation else 0f)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.daily_pulse_widget_01),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent
                            )
                            if (dailyPulse?.motivationalPill != null) {
                                Text(
                                    text = " • ${dailyPulse.motivationalPill}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = headerSummary,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                            maxLines = if (isExpanded) 3 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Right Quick Action Icons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    IconButton(
                        onClick = onOpenAiAssistant,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("btn_daily_pulse_chat")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SmartToy,
                            contentDescription = stringResource(R.string.daily_pulse_widget_04),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = { isExpanded = !isExpanded },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("btn_toggle_daily_pulse_expand")
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) stringResource(R.string.daily_pulse_widget_07) else stringResource(R.string.daily_pulse_widget_08),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Expandable Detail Drawer (Only shown when expanded)
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = 0.84f,
                        stiffness = 340f
                    )
                ) + fadeIn(animationSpec = tween(220)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = 0.95f,
                        stiffness = 380f
                    )
                ) + fadeOut(animationSpec = tween(150))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Divider(
                        color = primaryAccent.copy(alpha = 0.15f),
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    if (dailyPulse != null) {
                        Text(
                            text = com.example.calendar.PersianText.toPersianDigits(dailyPulse.summaryText),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = primaryAccent.copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.daily_pulse_widget_05,
                                            com.example.calendar.PersianText.toPersianDigits(dailyPulse.completedCount.toString()),
                                            com.example.calendar.PersianText.toPersianDigits(dailyPulse.totalCount.toString())
                                        ),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryAccent
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = onRefresh,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 30.dp)
                                    .pressScaleEffect(pressedScale = 0.94f)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(stringResource(R.string.daily_pulse_widget_02), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
