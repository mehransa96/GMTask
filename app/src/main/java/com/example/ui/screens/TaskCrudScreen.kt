package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calendar.JalaliCalendar
import com.example.data.*
import com.example.ui.TaskCrudViewModel
import com.example.ui.TaskStatusFilter
import com.example.ui.TaskUiEvent
import com.example.ui.TaskUiState
import com.example.ui.components.TaskEditDialog
import com.example.ui.components.TaskItemCard
import com.example.ui.theme.*
import com.example.ui.util.pressScaleEffect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Production-ready Compose UI layer screen that consumes [TaskCrudViewModel].
 * Demonstrates reactive state collection, CRUD operations, filtering, sorting,
 * workload metrics, and Undo snackbars.
 *
 * Created by Mehran Sabzali - GMTask
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCrudScreen(
    viewModel: TaskCrudViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showAddDialog by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskEntity?>(null) }
    var isQuickAddOpen by remember { mutableStateOf(false) }
    var quickAddText by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showStatsCard by remember { mutableStateOf(true) }

    // Listen to single-shot UI events for Snackbars with Undo
    LaunchedEffect(Unit) {
        viewModel.uiEvents.collectLatest { event ->
            when (event) {
                is TaskUiEvent.ShowSnackbar -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.actionLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        event.onAction?.invoke()
                    }
                }
                is TaskUiEvent.Error -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short
                    )
                }
                else -> { /* other events handled in UI state */ }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("task_crud_screen"),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .padding(16.dp)
                    .testTag("task_crud_snackbar_host")
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    showAddDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.task_crud_screen_06)) },
                text = { Text(stringResource(R.string.add_task_bottom_sheet_01), fontWeight = FontWeight.Bold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .pressScaleEffect(0.95f)
                    .testTag("fab_add_task")
            )
        }
    ) { innerPadding ->
        when (val state = uiState) {
            is TaskUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.testTag("loading_indicator"))
                }
            }

            is TaskUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                        Button(
                            onClick = { viewModel.resetFilters() },
                            modifier = Modifier.testTag("retry_button")
                        ) {
                            Text(stringResource(R.string.task_crud_screen_01))
                        }
                    }
                }
            }

            is TaskUiState.Success -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Top App Bar / Header
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (onBack != null) {
                                        IconButton(
                                            onClick = onBack,
                                            modifier = Modifier.testTag("back_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.email_auth_dialog_07))
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.task_crud_screen_02),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { showStatsCard = !showStatsCard },
                                        modifier = Modifier.testTag("toggle_stats_button")
                                    ) {
                                        Icon(
                                            imageVector = if (showStatsCard) Icons.Filled.Insights else Icons.Outlined.Insights,
                                            contentDescription = stringResource(R.string.task_crud_screen_07),
                                            tint = if (showStatsCard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Box {
                                        IconButton(
                                            onClick = { showSortMenu = true },
                                            modifier = Modifier.testTag("sort_menu_button")
                                        ) {
                                            Icon(Icons.Default.Sort, contentDescription = stringResource(R.string.task_crud_screen_08))
                                        }
                                        DropdownMenu(
                                            expanded = showSortMenu,
                                            onDismissRequest = { showSortMenu = false }
                                        ) {
                                            TaskSortOrder.entries.forEach { order ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = order.titleFa,
                                                            fontWeight = if (state.sortOrder == order) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        if (state.sortOrder == order) {
                                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                        }
                                                    },
                                                    onClick = {
                                                        viewModel.setSortOrder(order)
                                                        showSortMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Search Field
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = { Text(stringResource(R.string.task_crud_screen_03)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (state.searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { viewModel.setSearchQuery("") },
                                            modifier = Modifier.testTag("clear_search_button")
                                        ) {
                                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.notes_view_10))
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("task_search_input")
                            )
                        }
                    }

                    // Workload Statistics Card
                    AnimatedVisibility(
                        visible = showStatsCard,
                        enter = expandVertically(spring()) + fadeIn(),
                        exit = shrinkVertically(spring()) + fadeOut()
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("statistics_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.task_crud_screen_09, state.statistics.completedCount, state.statistics.totalCount),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${state.statistics.completionPercentage.toInt()}%",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                LinearProgressIndicator(
                                    progress = { state.statistics.completionPercentage / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatPill(
                                        label = stringResource(R.string.task_crud_screen_10),
                                        count = state.statistics.pendingCount,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    StatPill(
                                        label = stringResource(R.string.task_crud_screen_11),
                                        count = state.statistics.todayPendingCount,
                                        color = HighOrange
                                    )
                                    if (state.statistics.overdueCount > 0) {
                                        StatPill(
                                            label = stringResource(R.string.task_crud_screen_12),
                                            count = state.statistics.overdueCount,
                                            color = UrgentRed
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Status Segment Tabs (All, Pending, Completed)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskStatusFilter.entries.forEach { status ->
                            val isSelected = state.selectedStatus == status
                            val count = when (status) {
                                TaskStatusFilter.ALL -> state.allTasks.size
                                TaskStatusFilter.PENDING -> state.statistics.pendingCount
                                TaskStatusFilter.COMPLETED -> state.statistics.completedCount
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    viewModel.setStatusFilter(status)
                                },
                                label = { Text("${status.titleFa} ($count)") },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .pressScaleEffect(0.95f)
                                    .testTag("status_filter_${status.name.lowercase()}")
                            )
                        }
                    }

                    // Category Chips Bar
                    val availableCategories = remember(state.categories) {
                        listOf("همه") + state.categories
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableCategories.forEach { category ->
                            val isSelected = (state.selectedCategory == category) ||
                                    (category == "همه" && (state.selectedCategory == null || state.selectedCategory == "همه"))
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    viewModel.setCategory(if (category == "همه") null else category)
                                },
                                label = { Text(category) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .pressScaleEffect(0.95f)
                                    .testTag("category_chip_$category")
                            )
                        }
                    }

                    // Quick Task Input Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            TextField(
                                value = quickAddText,
                                onValueChange = { quickAddText = it },
                                placeholder = { Text(stringResource(R.string.task_crud_screen_04), fontSize = 14.sp) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_input")
                            )
                            IconButton(
                                onClick = {
                                    if (quickAddText.isNotBlank()) {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        viewModel.quickAddTask(quickAddText.trim())
                                        quickAddText = ""
                                    }
                                },
                                enabled = quickAddText.isNotBlank(),
                                modifier = Modifier
                                    .pressScaleEffect(0.92f)
                                    .testTag("quick_add_submit_button")
                            ) {
                                Icon(
                                    Icons.Default.Send,
                                    contentDescription = stringResource(R.string.task_crud_screen_13),
                                    tint = if (quickAddText.isNotBlank()) MaterialTheme.colorScheme.primary else Color.Gray
                                )
                            }
                        }
                    }

                    // Task List Content
                    if (state.tasks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(32.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.AssignmentTurnedIn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = if (state.searchQuery.isNotEmpty() || state.selectedCategory != null)
                                        stringResource(R.string.task_crud_screen_14)
                                    else
                                        stringResource(R.string.task_crud_screen_15),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (state.searchQuery.isNotEmpty() || state.selectedCategory != null) {
                                    TextButton(
                                        onClick = { viewModel.resetFilters() },
                                        modifier = Modifier.testTag("reset_filters_button")
                                    ) {
                                        Text(stringResource(R.string.task_crud_screen_05))
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("task_list_column")
                        ) {
                            items(
                                items = state.tasks,
                                key = { it.id }
                            ) { task ->
                                TaskItemCard(
                                    task = task,
                                    onToggleCompleted = {
                                        viewModel.toggleTaskCompletion(task)
                                    },
                                    onClick = {
                                        taskToEdit = task
                                    },
                                    onDelete = {
                                        viewModel.deleteTask(task)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .testTag("task_card_${task.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Task Edit / Add Dialog
    if (showAddDialog || taskToEdit != null) {
        TaskEditDialog(
            task = taskToEdit,
            initialDate = JalaliCalendar.now(),
            onSave = { updatedTask ->
                if (taskToEdit == null) {
                    viewModel.insertTask(updatedTask)
                } else {
                    viewModel.updateTask(updatedTask)
                }
                showAddDialog = false
                taskToEdit = null
            },
            onDismiss = {
                showAddDialog = false
                taskToEdit = null
            },
            onDelete = { task ->
                viewModel.deleteTask(task)
                showAddDialog = false
                taskToEdit = null
            }
        )
    }
}

@Composable
private fun StatPill(
    label: String,
    count: Int,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(color, CircleShape)
            )
            Text(
                text = "$label: $count",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}
