package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.ui.TaskStatusFilter
import com.example.ui.theme.*
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * A sleek, high-precision minimalist Checkbox designed for fast interaction,
 * complying with Android's 48dp minimum touch target guideline.
 */
@Composable
fun MinimalCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 24.dp,
    activeColor: Color = LowEmerald
) {
    val haptic = LocalHapticFeedback.current

    val checkboxScale by animateFloatAsState(
        targetValue = if (checked) 1.0f else 0.95f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "checkboxScale"
    )

    val bgColor by animateColorAsState(
        targetValue = if (checked) activeColor else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "checkboxBg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (checked) activeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        animationSpec = tween(durationMillis = 200),
        label = "checkboxBorder"
    )

    // Outer 48dp minimum clickable container
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, radius = 24.dp)
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center
    ) {
        // Visual Checkbox circle / rounded rect
        Box(
            modifier = Modifier
                .size(size)
                .scale(checkboxScale)
                .clip(RoundedCornerShape(7.dp))
                .background(bgColor)
                .border(
                    BorderStroke(1.8.dp, borderColor),
                    RoundedCornerShape(7.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = checked,
                enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                exit = fadeOut(tween(100)) + scaleOut()
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.minimal_task_list_03),
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.7f)
                )
            }
        }
    }
}

/**
 * A beautiful, minimal single task row for LazyColumn.
 */
@Composable
fun MinimalTaskItemRow(
    task: TaskEntity,
    onToggleCompleted: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val textColor by animateColorAsState(
        targetValue = if (task.isCompleted) {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(220),
        label = "taskTextColor"
    )

    val cardBgColor by animateColorAsState(
        targetValue = if (task.isCompleted) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(220),
        label = "taskCardBg"
    )

    val categoryColor = remember(task.category, task.categoryColor) {
        TaskCategories.getColor(task.category, task.categoryColor)
    }

    val priorityColor = when (task.priority) {
        TaskPriority.URGENT -> UrgentRed
        TaskPriority.HIGH -> HighOrange
        TaskPriority.MEDIUM -> MediumAmber
        TaskPriority.LOW -> LowEmerald
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScaleEffect(pressedScale = 0.985f)
            .testTag("minimal_task_row_${task.id}"),
        shape = RoundedCornerShape(14.dp),
        color = cardBgColor,
        border = BorderStroke(
            1.dp,
            if (task.isCompleted) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        ),
        tonalElevation = if (task.isCompleted) 0.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple()
                ) { onClick() }
                .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Interactive Checkbox
            MinimalCheckbox(
                checked = task.isCompleted,
                onCheckedChange = onToggleCompleted,
                modifier = Modifier.testTag("checkbox_${task.id}")
            )

            Spacer(modifier = Modifier.width(4.dp))

            // Main Content: Title, metadata tags
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Subtitle / Metadata row (category dot, due time, priority tag)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    // Category Indicator (Dot + Name)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(categoryColor.copy(alpha = if (task.isCompleted) 0.5f else 1.0f))
                        )
                        Text(
                            text = task.category,
                            fontSize = 11.sp,
                            color = if (task.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    // Due Time Badge (if specified)
                    task.dueTime?.let { time ->
                        Text(
                            text = "•",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = com.example.calendar.PersianText.toPersianDigits(time),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // High/Urgent priority indicator tag
                    if (task.priority == TaskPriority.HIGH || task.priority == TaskPriority.URGENT) {
                        Text(
                            text = "•",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Text(
                            text = task.priority.titleFa,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = priorityColor.copy(alpha = if (task.isCompleted) 0.5f else 1.0f)
                        )
                    }
                }
            }

            // Quick Delete Button (accessible 40dp target)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("delete_task_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.minimal_task_list_04),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Ultra-minimal quick add input bar with instant action.
 */
@Composable
fun MinimalQuickAddBar(
    onAddTask: (String) -> Unit,
    onAiAddTask: ((String) -> Unit)? = null,
    isAiAnalyzing: Boolean = false,
    modifier: Modifier = Modifier,
    placeholderText: String = "افزودن وظیفه یا تحلیل هوشمند با Gemini..."
) {
    var text by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current

    val submitTask = {
        if (text.isNotBlank()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (onAiAddTask != null) {
                onAiAddTask(text.trim())
            } else {
                onAddTask(text.trim())
            }
            text = ""
            focusManager.clearFocus()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("minimal_quick_add_bar"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Main Action / AI Sparkle Button
            if (onAiAddTask != null) {
                IconButton(
                    onClick = { submitTask() },
                    enabled = text.isNotBlank() && !isAiAnalyzing,
                    modifier = Modifier.size(40.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (text.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isAiAnalyzing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = stringResource(R.string.minimal_task_list_05),
                                    tint = if (text.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                IconButton(
                    onClick = { submitTask() },
                    enabled = text.isNotBlank(),
                    modifier = Modifier.size(40.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (text.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.minimal_task_list_06),
                                tint = if (text.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = {
                    Text(
                        text = placeholderText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        fontSize = 14.sp
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitTask() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_add_text_input")
            )

            if (text.isNotBlank()) {
                IconButton(
                    onClick = { text = "" }
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.email_auth_dialog_08),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Minimal progress and date header with smooth animated progress bar.
 */
@Composable
fun MinimalListHeader(
    totalTasks: Int,
    completedTasks: Int,
    modifier: Modifier = Modifier
) {
    val progress = if (totalTasks > 0) completedTasks.toFloat() / totalTasks.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "headerProgress"
    )

    val today = remember { JalaliCalendar.now() }
    val todayFormatted = remember { today.formatDetailed() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.minimal_task_list_01),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = todayFormatted,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (completedTasks == totalTasks && totalTasks > 0) {
                    LowEmerald.copy(alpha = 0.15f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    1.dp,
                    if (completedTasks == totalTasks && totalTasks > 0) LowEmerald.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            ) {
                Text(
                    text = stringResource(R.string.minimal_task_list_07, completedTasks, totalTasks),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (completedTasks == totalTasks && totalTasks > 0) LowEmerald else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Sleek Minimal Progress Line
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = if (completedTasks == totalTasks && totalTasks > 0) LowEmerald else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    }
}

/**
 * The complete MinimalTaskList component utilizing Jetpack Compose LazyColumn.
 */
@Composable
fun MinimalTaskList(
    tasks: List<TaskEntity>,
    onToggleTask: (TaskEntity, Boolean) -> Unit,
    onClickTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
    selectedStatus: TaskStatusFilter = TaskStatusFilter.ALL,
    onStatusFilterChange: ((TaskStatusFilter) -> Unit)? = null,
    onQuickAddTask: ((String) -> Unit)? = null,
    onAiAddTask: ((String) -> Unit)? = null,
    isAiAnalyzing: Boolean = false,
    showQuickAddBar: Boolean = true,
    showHeader: Boolean = true
) {
    val totalCount = tasks.size
    val completedCount = remember(tasks) { tasks.count { it.isCompleted } }

    val filteredTasks = remember(tasks, selectedStatus) {
        when (selectedStatus) {
            TaskStatusFilter.ALL -> tasks
            TaskStatusFilter.PENDING -> tasks.filter { !it.isCompleted }
            TaskStatusFilter.COMPLETED -> tasks.filter { it.isCompleted }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("minimal_task_list_container")
    ) {
        if (showHeader) {
            MinimalListHeader(
                totalTasks = totalCount,
                completedTasks = completedCount,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Minimal Status Filter Chips
        if (onStatusFilterChange != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskStatusFilter.entries.forEach { status ->
                    val isSelected = selectedStatus == status
                    val count = when (status) {
                        TaskStatusFilter.ALL -> totalCount
                        TaskStatusFilter.PENDING -> totalCount - completedCount
                        TaskStatusFilter.COMPLETED -> completedCount
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { onStatusFilterChange(status) },
                        label = {
                            Text(
                                text = "${status.titleFa} ($count)",
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        if (showQuickAddBar && (onQuickAddTask != null || onAiAddTask != null)) {
            MinimalQuickAddBar(
                onAddTask = onQuickAddTask ?: {},
                onAiAddTask = onAiAddTask,
                isAiAnalyzing = isAiAnalyzing,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Core LazyColumn
        if (filteredTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (selectedStatus == TaskStatusFilter.COMPLETED) Icons.Outlined.TaskAlt else Icons.Outlined.Checklist,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Text(
                        text = when (selectedStatus) {
                            TaskStatusFilter.COMPLETED -> stringResource(R.string.minimal_task_list_08)
                            TaskStatusFilter.PENDING -> stringResource(R.string.minimal_task_list_09)
                            TaskStatusFilter.ALL -> stringResource(R.string.minimal_task_list_10)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (selectedStatus == TaskStatusFilter.ALL && onQuickAddTask != null) {
                        Text(
                            text = stringResource(R.string.minimal_task_list_02),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = lazyListState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("minimal_lazy_column")
            ) {
                items(
                    items = filteredTasks,
                    key = { it.id }
                ) { task ->
                    MinimalTaskItemRow(
                        task = task,
                        onToggleCompleted = { completed -> onToggleTask(task, completed) },
                        onClick = { onClickTask(task) },
                        onDelete = { onDeleteTask(task) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}
