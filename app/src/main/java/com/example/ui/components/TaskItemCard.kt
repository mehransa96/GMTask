package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.ui.theme.*

private sealed interface DeadlineUrgency {
    data object Normal : DeadlineUrgency
    data class Imminent(val minutesRemaining: Int) : DeadlineUrgency
    data object Overdue : DeadlineUrgency
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskItemCard(
    task: TaskEntity,
    onToggleCompleted: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val priorityColor = when (task.priority) {
        TaskPriority.URGENT -> UrgentRed
        TaskPriority.HIGH -> HighOrange
        TaskPriority.MEDIUM -> MediumAmber
        TaskPriority.LOW -> LowEmerald
    }

    // Calculate deadline urgency if task has a due time and is not completed
    val urgencyStatus = remember(task.dueDateJalali, task.dueTime, task.isCompleted) {
        if (task.isCompleted || task.dueTime.isNullOrBlank()) {
            DeadlineUrgency.Normal
        } else {
            val todayStr = JalaliCalendar.now().formatNumeric(false)
            val dateComparison = task.dueDateJalali.compareTo(todayStr)
            if (dateComparison < 0) {
                // Past due date
                DeadlineUrgency.Overdue
            } else if (dateComparison == 0) {
                // Due date is today; compare time against current hour and minute
                val timeParts = task.dueTime.split(":")
                if (timeParts.size == 2) {
                    val dueHour = timeParts[0].toIntOrNull() ?: 0
                    val dueMinute = timeParts[1].toIntOrNull() ?: 0
                    val cal = java.util.Calendar.getInstance()
                    val currentHour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                    val currentMinute = cal.get(java.util.Calendar.MINUTE)
                    val diffMinutes = (dueHour * 60 + dueMinute) - (currentHour * 60 + currentMinute)
                    when {
                        diffMinutes < 0 -> DeadlineUrgency.Overdue
                        diffMinutes in 0..120 -> DeadlineUrgency.Imminent(diffMinutes)
                        else -> DeadlineUrgency.Normal
                    }
                } else {
                    DeadlineUrgency.Normal
                }
            } else {
                DeadlineUrgency.Normal
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            task.isCompleted -> LowEmerald.copy(alpha = 0.05f)
            else -> MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (isSelected) 4.dp else if (task.isCompleted) 0.dp else 2.dp,
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            when {
                isSelected -> MaterialTheme.colorScheme.primary
                task.isCompleted -> LowEmerald.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_item_${task.id}")
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("select_checkbox_${task.id}")
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                // Checkbox with anchored soft-green circular accent when completed
                Surface(
                    shape = CircleShape,
                    color = if (task.isCompleted) LowEmerald.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(
                        1.dp,
                        if (task.isCompleted) LowEmerald.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LottieAnimatedCheckbox(
                            checked = task.isCompleted,
                            onCheckedChange = onToggleCompleted,
                            modifier = Modifier.testTag("task_checkbox_${task.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (task.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Completed status badge
                    if (task.isCompleted) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LowEmerald.copy(alpha = 0.15f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = LowEmerald,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "انجام شد",
                                    color = LowEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Priority chip
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (task.isCompleted) priorityColor.copy(alpha = 0.08f) else priorityColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = task.priority.titleFa,
                            color = if (task.isCompleted) priorityColor.copy(alpha = 0.65f) else priorityColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    // Category
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = task.category,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    // Due Time chip with Urgency Indicator
                    if (task.dueTime != null) {
                        when (urgencyStatus) {
                            is DeadlineUrgency.Overdue -> {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = UrgentRed.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, UrgentRed.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = "زمان گذشته از موعد",
                                            tint = UrgentRed,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "${task.dueTime} (گذشته از موعد)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = UrgentRed
                                        )
                                    }
                                }
                            }
                            is DeadlineUrgency.Imminent -> {
                                val remainingText = if (urgencyStatus.minutesRemaining <= 60) {
                                    "${urgencyStatus.minutesRemaining} دقیقه مانده"
                                } else {
                                    "کمتر از ۲ ساعت"
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MediumAmber.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, MediumAmber.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = "نزدیک موعد ددلاین",
                                            tint = MediumAmber,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "${task.dueTime} ($remainingText)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MediumAmber
                                        )
                                    }
                                }
                            }
                            DeadlineUrgency.Normal -> {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = task.dueTime,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (task.hasAlarm) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "دارای اعلان",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    if (task.recurrence != TaskRecurrence.NONE) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = "تکرار شونده",
                            tint = AccentTeal,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (!isSelectionMode) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_task_${task.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف وظیفه",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
