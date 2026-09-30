package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence
import com.example.data.TaskSortOrder
import com.example.ui.TaskViewModel
import com.example.ui.components.DailyPulseWidget
import com.example.ui.components.EmptyTasksState
import com.example.ui.components.FocusModeBanner
import com.example.ui.components.FocusModeEmptyState
import com.example.ui.components.GeminiSmartTaskInputBar
import com.example.ui.components.MinimalTaskList
import com.example.ui.components.VoiceToTaskDialog
import com.example.ui.screens.tasks.BatchActionBar
import com.example.ui.screens.tasks.BatchDeleteConfirmDialog
import com.example.ui.screens.tasks.CategoryFilterRow
import com.example.ui.screens.tasks.FocusModeBackdrop
import com.example.ui.screens.tasks.RecurringDeleteDialog
import com.example.ui.screens.tasks.SelectionTopBar
import com.example.ui.screens.tasks.TaskCardActions
import com.example.ui.screens.tasks.TaskListContent
import com.example.ui.screens.tasks.TaskListFabs
import com.example.ui.screens.tasks.TaskListTopBar
import com.example.ui.screens.tasks.TaskSearchField
import com.example.ui.screens.tasks.TaskStatusFilterRow
import com.example.ui.screens.tasks.rememberCategoryChips
import kotlinx.coroutines.launch

/**
 * The main task screen. It only collects state and wires callbacks; filtering, sorting and
 * counting happen in [TaskViewModel.taskListState], and each section lives in `screens/tasks/`.
 */
@Composable
fun TaskListView(
    viewModel: TaskViewModel,
    onEditTask: (TaskEntity) -> Unit,
    onAddNewTask: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTaskCrudManager: (() -> Unit)? = null,
    onOpenAiAssistant: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.taskListState.collectAsState()
    val query by viewModel.query.collectAsState()
    val allCategories by viewModel.allCategories.collectAsState()
    val today by viewModel.today.collectAsState()
    val isTwoColumn by viewModel.isTwoColumnLayout.collectAsState()
    val isMinimalMode by viewModel.isMinimalMode.collectAsState()
    val isAiTaskCreating by viewModel.isAiTaskCreating.collectAsState()
    val lastAiCreatedTask by viewModel.lastAiCreatedTask.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val recurringNotification by viewModel.recurringNotification.collectAsState()

    val isFocusMode = query.focusMode
    val categoryChips = rememberCategoryChips(allCategories)

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showVoiceToTaskDialog by rememberSaveable { mutableStateOf(false) }
    var showBatchDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var recurringTaskToDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var selectedTaskIds by rememberSaveable { mutableStateOf(setOf<Long>()) }
    val isSelectionMode = selectedTaskIds.isNotEmpty()

    // Drop selections of tasks that disappeared (deleted here, or via sync from another device).
    LaunchedEffect(state.filteredTasks) {
        val visibleIds = state.filteredTasks.mapTo(HashSet()) { it.id }
        if (!visibleIds.containsAll(selectedTaskIds)) selectedTaskIds = selectedTaskIds intersect visibleIds
    }

    LaunchedEffect(recurringNotification) {
        recurringNotification?.let { message ->
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            viewModel.dismissRecurringNotification()
        }
    }

    fun toggleSelection(task: TaskEntity) {
        selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
    }

    fun selectedTasks(): List<TaskEntity> = state.filteredTasks.filter { it.id in selectedTaskIds }

    fun deleteWithUndo(task: TaskEntity) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.deleteTask(task)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "«${task.title}» حذف شد",
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreTask(task)
        }
    }

    fun requestDelete(task: TaskEntity) {
        if (task.recurrence != TaskRecurrence.NONE) recurringTaskToDelete = task else deleteWithUndo(task)
    }

    val cardActions = remember(viewModel, isSelectionMode) {
        TaskCardActions(
            onToggle = { task, done -> if (isSelectionMode) toggleSelection(task) else viewModel.toggleTaskCompletion(task, done) },
            onClick = { task -> if (isSelectionMode) toggleSelection(task) else onEditTask(task) },
            onLongClick = { task ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                toggleSelection(task)
            },
            onDelete = { task -> requestDelete(task) }
        )
    }

    // Infinite scrolling: request the next page when the last items become visible.
    val shouldLoadMore by remember(isTwoColumn) {
        derivedStateOf {
            val (total, lastVisible, threshold) = if (isTwoColumn) {
                val info = gridState.layoutInfo
                Triple(info.totalItemsCount, info.visibleItemsInfo.lastOrNull()?.index ?: 0, 6)
            } else {
                val info = listState.layoutInfo
                Triple(info.totalItemsCount, info.visibleItemsInfo.lastOrNull()?.index ?: 0, 4)
            }
            total > 0 && lastVisible >= total - threshold
        }
    }
    LaunchedEffect(shouldLoadMore, state.hasMore) {
        if (shouldLoadMore && state.hasMore) viewModel.loadMoreTasks()
    }

    val isFabExpanded by remember(isTwoColumn) {
        derivedStateOf {
            if (isTwoColumn) gridState.firstVisibleItemIndex == 0 else listState.firstVisibleItemIndex == 0
        }
    }

    BackHandler(enabled = isSelectionMode) { selectedTaskIds = emptySet() }

    Box(modifier = modifier.fillMaxSize()) {
        if (isFocusMode) FocusModeBackdrop()

        Scaffold(
            containerColor = if (isFocusMode) Color.Transparent else MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .padding(bottom = if (isSelectionMode) 76.dp else 12.dp)
                        .testTag("tasks_snackbar_host")
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        actionColor = MaterialTheme.colorScheme.inversePrimary,
                        actionContentColor = MaterialTheme.colorScheme.inversePrimary
                    )
                }
            },
            topBar = {
                if (isSelectionMode) {
                    val allFilteredIds = state.filteredTasks.mapTo(HashSet()) { it.id }
                    val isAllSelected = allFilteredIds.isNotEmpty() && selectedTaskIds.containsAll(allFilteredIds)
                    SelectionTopBar(
                        selectedCount = selectedTaskIds.size,
                        isAllSelected = isAllSelected,
                        onClearSelection = { selectedTaskIds = emptySet() },
                        onToggleSelectAll = { selectedTaskIds = if (isAllSelected) emptySet() else allFilteredIds },
                        onCompleteSelected = {
                            viewModel.batchSetCompleted(selectedTasks(), true)
                            selectedTaskIds = emptySet()
                        },
                        onMarkSelectedPending = {
                            viewModel.batchSetCompleted(selectedTasks(), false)
                            selectedTaskIds = emptySet()
                        },
                        onDeleteSelected = { showBatchDeleteConfirm = true }
                    )
                } else {
                    TaskListTopBar(
                        today = today,
                        isFocusMode = isFocusMode,
                        isTwoColumn = isTwoColumn,
                        isMinimalMode = isMinimalMode,
                        syncState = syncStatus.state,
                        onToggleFocusMode = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleFocusMode()
                        },
                        onSyncNow = viewModel::syncNow,
                        onToggleColumns = { viewModel.setTwoColumnLayout(!isTwoColumn) },
                        onToggleMinimalMode = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleMinimalMode()
                        },
                        onOpenTaskCrudManager = onOpenTaskCrudManager,
                        onOpenSettings = onOpenSettings
                    )
                }
            },
            floatingActionButton = {
                if (isSelectionMode) {
                    BatchActionBar(
                        selectedCount = selectedTaskIds.size,
                        onComplete = {
                            viewModel.batchSetCompleted(selectedTasks(), true)
                            selectedTaskIds = emptySet()
                        },
                        onMarkPending = {
                            viewModel.batchSetCompleted(selectedTasks(), false)
                            selectedTaskIds = emptySet()
                        },
                        onDelete = { showBatchDeleteConfirm = true }
                    )
                } else {
                    TaskListFabs(
                        expanded = isFabExpanded,
                        onVoiceInput = { showVoiceToTaskDialog = true },
                        onAddTask = onAddNewTask
                    )
                }
            },
            floatingActionButtonPosition = if (isSelectionMode) FabPosition.Center else FabPosition.End,
            modifier = Modifier.fillMaxSize()
        ) { padding ->
            if (isMinimalMode && !isFocusMode) {
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    MinimalTaskList(
                        tasks = state.filteredTasks,
                        onToggleTask = cardActions.onToggle,
                        onClickTask = cardActions.onClick,
                        onDeleteTask = cardActions.onDelete,
                        onQuickAddTask = { title -> viewModel.quickAddTask(title) },
                        onAiAddTask = { text -> viewModel.createTaskWithGemini(text) },
                        isAiAnalyzing = isAiTaskCreating,
                        selectedStatus = query.status,
                        onStatusFilterChange = viewModel::setStatusFilter,
                        lazyListState = listState,
                        showQuickAddBar = true,
                        showHeader = true
                    )
                }
                return@Scaffold
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 14.dp)
            ) {
                if (isFocusMode) {
                    FocusModeBanner(
                        taskCount = state.focusTotalCount,
                        completedCount = state.focusCompletedCount,
                        onExitFocusMode = { viewModel.setFocusMode(false) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                } else {
                    if (query.search.isBlank()) {
                        GeminiSmartTaskInputBar(
                            isAnalyzing = isAiTaskCreating,
                            onSubmitInput = { input -> viewModel.createTaskWithGemini(input) },
                            lastCreatedTask = lastAiCreatedTask,
                            onDismissFeedback = viewModel::clearAiCreationFeedback,
                            onEditCreatedTask = onEditTask,
                            onOpenVoiceInput = { showVoiceToTaskDialog = true },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        val dailyPulse by viewModel.dailyPulse.collectAsState()
                        val isDailyPulseLoading by viewModel.isDailyPulseLoading.collectAsState()
                        DailyPulseWidget(
                            dailyPulse = dailyPulse,
                            isLoading = isDailyPulseLoading,
                            onRefresh = viewModel::refreshDailyPulse,
                            onDeadlineClick = { taskId -> viewModel.allTasks.value.find { it.id == taskId }?.let(onEditTask) },
                            onAddNewTask = onAddNewTask,
                            onOpenAiAssistant = onOpenAiAssistant,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    TaskSearchField(
                        query = query.search,
                        onQueryChange = viewModel::setSearchQuery,
                        onVoiceInput = { showVoiceToTaskDialog = true }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                TaskStatusFilterRow(
                    selected = query.status,
                    counts = state.statusCounts,
                    onSelect = { status ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.setStatusFilter(status)
                    }
                )

                if (!isFocusMode) {
                    Spacer(modifier = Modifier.height(4.dp))
                    CategoryFilterRow(
                        categories = categoryChips,
                        selectedCategory = query.category,
                        todayCounts = state.todayCategoryCounts,
                        isSortedByCategory = query.sortOrder == TaskSortOrder.CATEGORY,
                        onToggleSortByCategory = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleCategorySorting()
                        },
                        onSelectCategory = { category ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setCategoryFilter(category)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                when {
                    state.isEmpty && isFocusMode -> FocusModeEmptyState(
                        onExitFocusMode = { viewModel.setFocusMode(false) },
                        onAddNewTask = onAddNewTask
                    )
                    state.isEmpty -> {
                        val searching = query.search.isNotBlank()
                        EmptyTasksState(
                            title = if (searching) stringResource(R.string.task_list_view_01) else stringResource(R.string.task_list_view_02),
                            subtitle = if (searching) stringResource(R.string.task_list_view_03) else stringResource(R.string.task_list_view_04),
                            actionText = if (searching) null else stringResource(R.string.task_edit_dialog_20),
                            onActionClick = if (searching) null else onAddNewTask
                        )
                    }
                    else -> TaskListContent(
                        state = state,
                        isTwoColumn = isTwoColumn,
                        isFocusMode = isFocusMode,
                        selectedTaskIds = selectedTaskIds,
                        actions = cardActions,
                        listState = listState,
                        gridState = gridState,
                        onLoadMore = viewModel::loadMoreTasks
                    )
                }
            }
        }
    }

    if (showBatchDeleteConfirm) {
        BatchDeleteConfirmDialog(
            count = selectedTaskIds.size,
            onConfirm = {
                viewModel.batchDeleteTasks(selectedTasks())
                selectedTaskIds = emptySet()
                showBatchDeleteConfirm = false
            },
            onDismiss = { showBatchDeleteConfirm = false }
        )
    }

    recurringTaskToDelete?.let { target ->
        RecurringDeleteDialog(
            taskTitle = target.title,
            onDeleteOccurrence = {
                deleteWithUndo(target)
                recurringTaskToDelete = null
            },
            onDeleteSeries = {
                viewModel.deleteTaskWithSeriesOption(target, deleteEntireSeries = true)
                recurringTaskToDelete = null
                coroutineScope.launch { snackbarHostState.showSnackbar("تمام وظایف این سری تکرار حذف شدند") }
            },
            onDismiss = { recurringTaskToDelete = null }
        )
    }

    if (showVoiceToTaskDialog) {
        VoiceToTaskDialog(
            isOpen = true,
            onDismiss = { showVoiceToTaskDialog = false },
            onSaveTask = viewModel::saveTask,
            onOpenManualEdit = onEditTask,
            onVoiceCommandCaptured = { text -> viewModel.addRecentVoiceCommand(text) }
        )
    }
}
