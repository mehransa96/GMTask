package com.example.ui.components

import com.example.ui.theme.surfaceDepth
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
    val style = com.example.ui.theme.AppTheme.glass
    val cardShape = style.panelShape()

    val priorityColor = when (task.priority) {
        TaskPriority.URGENT -> UrgentRed
        TaskPriority.HIGH -> HighOrange
        TaskPriority.MEDIUM -> MediumAmber
        TaskPriority.LOW -> PriorityLow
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
                    .clip(cardShape)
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
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = if (task.isCompleted) stringResource(R.string.task_item_card_09) else stringResource(R.string.task_item_card_10),
                            color = MaterialTheme.colorScheme.onPrimary,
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
                            color = MaterialTheme.colorScheme.onError,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(R.string.minimal_task_list_04),
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    ) {
        // Flat, borderless card on a quiet surface step; selection is the only state with an
        // accent outline. Completed tasks fade instead of adding badges.
        val scheme = MaterialTheme.colorScheme
        val animatedCardColor by animateColorAsState(
            targetValue = if (isSelected) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
            ),
            label = "taskCardBgColor"
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("task_card_${task.id}")
                .pressScaleEffect(pressedScale = 0.98f)
                .surfaceDepth(style, cardShape, isSelected)
                .clip(cardShape)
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
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = animatedCardColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            // Liquid Glass presets light the card's rim; selection still wins with its accent.
            border = if (isSelected) BorderStroke(1.dp, scheme.primary) else style.rim
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isGrid) 10.dp else 12.dp, vertical = if (isGrid) 10.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(checkedColor = scheme.primary, uncheckedColor = scheme.outline),
                        modifier = Modifier
                            .size(if (isGrid) 28.dp else 32.dp)
                            .testTag("select_checkbox_${task.id}")
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(if (isGrid) 28.dp else 32.dp)) {
                        LottieAnimatedCheckbox(
                            checked = task.isCompleted,
                            onCheckedChange = onToggleCompleted,
                            modifier = Modifier.testTag("task_checkbox_${task.id}")
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = if (isGrid) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (task.isCompleted) scheme.onSurfaceVariant.copy(alpha = 0.7f) else scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    TaskDescriptionBlock(task, onToggleSubtask = if (isSelectionMode || isGrid) null else onToggleSubtask, compact = isGrid)
                    TaskMetaLine(task, urgencyStatus, priorityColor, compact = isGrid)
                }
            }
        }
    }
}

/**
 * One quiet line under the title: time (red when overdue, accent when close), priority only
 * when it is high or urgent, category, repeat, reminder and tags — text and small icons, no pills.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskMetaLine(task: TaskEntity, urgency: DeadlineUrgency, priorityColor: Color, compact: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (task.isCompleted) 0.6f else 1f)
    val size = if (compact) 10.sp else 11.5.sp
    val iconSize = if (compact) 11.dp else 13.dp
    Spacer(modifier = Modifier.height(4.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (task.dueTime != null) {
            val (timeColor, label, description) = when {
                task.isCompleted -> Triple(muted, com.example.calendar.PersianText.toPersianDigits(task.dueTime), null)
                urgency is DeadlineUrgency.Overdue -> Triple(UrgentRed, DeadlineUrgency.label(task.dueTime, urgency), stringResource(R.string.task_item_card_05))
                urgency is DeadlineUrgency.Imminent -> Triple(MaterialTheme.colorScheme.primary, DeadlineUrgency.label(task.dueTime, urgency), stringResource(R.string.task_item_card_06))
                else -> Triple(muted, com.example.calendar.PersianText.toPersianDigits(task.dueTime), null)
            }
            MetaItem(Icons.Default.Schedule, label, timeColor, size, iconSize, description, bold = timeColor != muted)
        }
        if (!task.isCompleted && (task.priority == TaskPriority.URGENT || task.priority == TaskPriority.HIGH)) {
            MetaItem(Icons.Default.Flag, task.priority.titleFa, priorityColor, size, iconSize, bold = true)
        }
        MetaItem(TaskCategories.getIcon(task.category), task.category, muted, size, iconSize)
        if (task.recurrence != TaskRecurrence.NONE) {
            MetaItem(
                Icons.Default.Repeat,
                if (compact) "" else task.recurrence.getSummary(task.recurrenceInterval, task.recurrenceDaysOfWeek, task.recurrenceEndDateJalali),
                muted, size, iconSize, stringResource(R.string.task_item_card_08)
            )
        }
        if (task.hasAlarm) {
            MetaItem(Icons.Default.NotificationsNone, "", muted, size, iconSize, stringResource(R.string.task_item_card_07))
        }
        com.example.util.Tags.parse(task.tags).forEach { tag ->
            Text("#$tag", fontSize = size, color = muted, maxLines = 1)
        }
    }
}

@Composable
private fun MetaItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color,
    size: androidx.compose.ui.unit.TextUnit,
    iconSize: androidx.compose.ui.unit.Dp,
    description: String? = null,
    bold: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = description, tint = color, modifier = Modifier.size(iconSize))
        if (text.isNotEmpty()) {
            Spacer(modifier = Modifier.width(3.dp))
            Text(text, fontSize = size, color = color, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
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
        // Links, e-mail addresses and phone numbers in the description can be tapped.
        LinkifiedText(
            text = plain,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = if (compact) 1 else 2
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
