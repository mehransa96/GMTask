package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.ui.theme.*
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

/** Current minute of the day, updated on each minute boundary so deadline chips stay live. */
@Composable
private fun rememberMinuteOfDay(): Int {
    fun now(): Int = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    val minute by produceState(initialValue = now()) {
        while (true) {
            kotlinx.coroutines.delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = now()
        }
    }
    return minute
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TaskItemCard(
    task: TaskEntity,
    onToggleCompleted: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    isGrid: Boolean = false,
    modifier: Modifier = Modifier,
    /** Ticks the subtask on that line of the description (`- [ ]` lines); null = read-only. */
    onToggleSubtask: ((lineIndex: Int) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current

    val priorityColor = when (task.priority) {
        TaskPriority.URGENT -> UrgentRed
        TaskPriority.HIGH -> HighOrange
        TaskPriority.MEDIUM -> MediumAmber
        TaskPriority.LOW -> LowEmerald
    }

    // Recomputed every minute: a remembered value used to freeze "25 minutes left" for hours.
    val minuteOfDay = rememberMinuteOfDay()
    val urgencyStatus = remember(task.dueDateJalali, task.dueTime, task.isCompleted, minuteOfDay) {
        DeadlineUrgency.of(task.dueDateJalali, task.dueTime, task.isCompleted, JalaliCalendar.now(), minuteOfDay)
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            if (isSelectionMode) {
                false
            } else {
                when (dismissValue) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        // Swipe Right / Start-to-End: Toggle Complete with haptic feedback
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleCompleted(!task.isCompleted)
                        false // Snap card back smoothly
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        // Swipe Left / End-to-Start: Delete Task with haptic feedback
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDelete()
                        // Snap back: the list removes the row once the task is gone. Dismissing here
                        // left a blank row when the delete was cancelled (recurring-series dialog).
                        false
                    }
                    SwipeToDismissBoxValue.Settled -> false
                }
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.35f }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !isSelectionMode && !isGrid,
        enableDismissFromEndToStart = !isSelectionMode && !isGrid,
        modifier = modifier.fillMaxWidth(),
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isCompleting = direction == SwipeToDismissBoxValue.StartToEnd
            val isDeleting = direction == SwipeToDismissBoxValue.EndToStart

            val bgColor by animateColorAsState(
                targetValue = when (dismissState.targetValue) {
                    SwipeToDismissBoxValue.StartToEnd -> LowEmerald
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error
                    SwipeToDismissBoxValue.Settled -> when (direction) {
                        SwipeToDismissBoxValue.StartToEnd -> LowEmerald.copy(alpha = 0.88f)
                        SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error.copy(alpha = 0.88f)
                        else -> Color.Transparent
                    }
                },
                label = "swipe_bg_color"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .padding(horizontal = 16.dp),
                contentAlignment = if (isCompleting) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                if (isCompleting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (task.isCompleted) Icons.Default.RemoveDone else Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.task_item_card_02),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = if (task.isCompleted) stringResource(R.string.task_item_card_09) else stringResource(R.string.task_item_card_10),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                } else if (isDeleting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.task_item_card_01),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(R.string.minimal_task_list_04),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    ) {
        val targetCardColor = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            task.isCompleted -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surface
        }
        val animatedCardColor by animateColorAsState(
            targetValue = targetCardColor,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
            ),
            label = "taskCardBgColor"
        )

        val targetElevation = if (isSelected) 3.dp else if (task.isCompleted) 0.5.dp else 1.5.dp
        val animatedElevation by androidx.compose.animation.core.animateDpAsState(
            targetValue = targetElevation,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
            ),
            label = "taskCardElevation"
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("task_card_${task.id}")
                .pressScaleEffect(pressedScale = 0.98f)
                .clip(RoundedCornerShape(14.dp))
                // Swipe gestures are invisible to TalkBack; expose the same actions explicitly.
                .semantics {
                    if (!isSelectionMode) {
                        customActions = listOf(
                            CustomAccessibilityAction(if (task.isCompleted) "علامت به عنوان ناتمام" else "تکمیل وظیفه") {
                                onToggleCompleted(!task.isCompleted); true
                            },
                            CustomAccessibilityAction("حذف وظیفه") { onDelete(); true }
                        )
                    }
                }
                .combinedClickable(
                    onClickLabel = if (isSelectionMode) "انتخاب" else "ویرایش وظیفه",
                    onLongClickLabel = if (onLongClick != null) "حالت انتخاب چندتایی" else null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick?.invoke()
                    }
                ),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = animatedCardColor),
            elevation = CardDefaults.cardElevation(defaultElevation = animatedElevation),
            border = if (isSelected) {
                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            } else if (task.isCompleted) {
                BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            } else {
                BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        ) {
            if (isGrid) {
                // Grid layout (compact multi-column view)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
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
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("select_checkbox_${task.id}")
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = if (task.isCompleted) LowEmerald.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(
                                    1.dp,
                                    if (task.isCompleted) LowEmerald.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    LottieAnimatedCheckbox(
                                        checked = task.isCompleted,
                                        onCheckedChange = onToggleCompleted,
                                        modifier = Modifier.testTag("task_checkbox_${task.id}")
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Priority Pill
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (task.isCompleted) priorityColor.copy(alpha = 0.1f) else priorityColor.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = task.priority.titleFa,
                                    color = priorityColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }

                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Title
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )

                    TaskDescriptionBlock(task, onToggleSubtask = null, compact = true)
                    TaskTagsLine(task.tags)

                    Spacer(modifier = Modifier.height(8.dp))

                    // Bottom Metadata Chips (FlowRow ensures no clipping)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Category with Color Tagging
                        val categoryColor = TaskCategories.getColor(task.category, task.categoryColor)
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = categoryColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.8.dp, categoryColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(categoryColor, CircleShape)
                                )
                                Text(
                                    text = task.category,
                                    color = categoryColor,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        // Due Time & Urgency
                        if (task.dueTime != null) {
                            val isOverdue = urgencyStatus is DeadlineUrgency.Overdue
                            val isImminent = urgencyStatus is DeadlineUrgency.Imminent
                            val badgeColor = when {
                                isOverdue -> UrgentRed
                                isImminent -> MediumAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = when {
                                    isOverdue -> UrgentRed.copy(alpha = 0.12f)
                                    isImminent -> MediumAmber.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = badgeColor,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = com.example.calendar.PersianText.toPersianDigits(task.dueTime),
                                        fontSize = 10.sp,
                                        fontWeight = if (isOverdue || isImminent) FontWeight.Bold else FontWeight.Normal,
                                        color = badgeColor
                                    )
                                }
                            }
                        }

                        if (task.hasAlarm) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = stringResource(R.string.task_item_card_03),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        if (task.recurrence != TaskRecurrence.NONE) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Repeat,
                                        contentDescription = stringResource(R.string.task_item_card_04),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = task.recurrence.getSummary(task.recurrenceInterval, task.recurrenceDaysOfWeek, task.recurrenceEndDateJalali),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Standard Single-Column List Layout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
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
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    // Content Column
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        TaskDescriptionBlock(task, onToggleSubtask = if (isSelectionMode) null else onToggleSubtask, compact = false)
                        TaskTagsLine(task.tags)

                        Spacer(modifier = Modifier.height(6.dp))

                        // Metadata Row (FlowRow)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Completion Badge
                            if (task.isCompleted) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = LowEmerald.copy(alpha = 0.12f),
                                    border = BorderStroke(0.8.dp, LowEmerald.copy(alpha = 0.4f))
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
                                            text = stringResource(R.string.notification_action_done),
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

                            // Category with Color Tagging
                            val compactCatColor = TaskCategories.getColor(task.category, task.categoryColor)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = compactCatColor.copy(alpha = 0.12f),
                                border = BorderStroke(0.8.dp, compactCatColor.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(compactCatColor, CircleShape)
                                    )
                                    Text(
                                        text = task.category,
                                        color = compactCatColor,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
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
                                                    contentDescription = stringResource(R.string.task_item_card_05),
                                                    tint = UrgentRed,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = DeadlineUrgency.label(task.dueTime, urgencyStatus),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = UrgentRed
                                                )
                                            }
                                        }
                                    }
                                    is DeadlineUrgency.Imminent -> {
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
                                                    contentDescription = stringResource(R.string.task_item_card_06),
                                                    tint = MediumAmber,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = DeadlineUrgency.label(task.dueTime, urgencyStatus),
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
                                                    text = com.example.calendar.PersianText.toPersianDigits(task.dueTime),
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
                                    contentDescription = stringResource(R.string.task_item_card_07),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            if (task.recurrence != TaskRecurrence.NONE) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Repeat,
                                            contentDescription = stringResource(R.string.task_item_card_08),
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = task.recurrence.getSummary(task.recurrenceInterval, task.recurrenceDaysOfWeek, task.recurrenceEndDateJalali),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                }
            }
        }
    }
}

/**
 * The description line, or for a description with `- [ ]` lines the subtask progress
 * ("زیرکارها ۲ از ۵"); tapping it unfolds the subtasks, which can be ticked in place.
 */
@Composable
private fun TaskDescriptionBlock(task: TaskEntity, onToggleSubtask: ((Int) -> Unit)?, compact: Boolean) {
    if (task.description.isBlank()) return
    val items = remember(task.description) { com.example.util.NoteChecklist.items(task.description) }
    val plain = remember(task.description, items) {
        val itemLines = items.map { it.lineIndex }.toSet()
        task.description.lines().filterIndexed { i, line -> i !in itemLines && line.isNotBlank() }.joinToString(" ")
    }
    Spacer(modifier = Modifier.height(2.dp))
    if (plain.isNotBlank()) {
        Text(
            text = plain,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    if (items.isEmpty()) return
    val done = items.count { it.done }
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !compact) { expanded = !expanded }
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("subtasks_${task.id}")
    ) {
        Icon(Icons.Default.Checklist, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = com.example.calendar.PersianText.toPersianDigits("زیرکارها $done از ${items.size}"),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        if (!compact) {
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "بستن زیرکارها" else "نمایش زیرکارها",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
    if (expanded && !compact) {
        items.forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = onToggleSubtask != null) { onToggleSubtask?.invoke(item.lineIndex) }
                    .padding(vertical = 2.dp)
                    .testTag("subtask_${task.id}_${item.lineIndex}")
            ) {
                Icon(
                    if (item.done) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = if (item.done) "انجام شده" else "انجام نشده",
                    tint = if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    item.text,
                    fontSize = 12.sp,
                    textDecoration = if (item.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                    color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** The task's tags as a single muted "#tag  #tag" line; nothing when it has none. */
@Composable
private fun TaskTagsLine(raw: String) {
    val tags = com.example.util.Tags.parse(raw)
    if (tags.isEmpty()) return
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = tags.joinToString("  ") { "#$it" },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
