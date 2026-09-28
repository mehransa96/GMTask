package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence
import com.example.ui.TaskStatusFilter
import com.example.ui.TaskViewModel
import com.example.ui.components.MinimalTaskList
import com.example.ui.components.VoiceToTaskDialog
import com.example.ui.util.pressScaleEffect
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinimalTaskListView(
    viewModel: TaskViewModel,
    onEditTask: (TaskEntity) -> Unit,
    onAddNewTask: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allTasks by viewModel.allTasks.collectAsState()
    val selectedStatus by viewModel.selectedStatusFilter.collectAsState()
    val isMinimalMode by viewModel.isMinimalMode.collectAsState()
    val isAiTaskCreating by viewModel.isAiTaskCreating.collectAsState()
    val lastAiCreatedTask by viewModel.lastAiCreatedTask.collectAsState()

    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    var showVoiceToTaskDialog by remember { mutableStateOf(false) }

    val handleDeleteWithUndo: (TaskEntity) -> Unit = { task ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.deleteTask(task)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "«${task.title}» حذف شد",
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.saveTask(task)
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "لیست وظایف",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("btn_minimal_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "تنظیمات"
                        )
                    }
                },
                actions = {
                    // Voice To Task Dialog Trigger
                    IconButton(
                        onClick = { showVoiceToTaskDialog = true },
                        modifier = Modifier.testTag("btn_minimal_voice")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "ثبت صوتی وظیفه",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Toggle View Mode (Minimal <-> Rich Dashboard)
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleMinimalMode()
                        },
                        modifier = Modifier.testTag("btn_toggle_view_mode")
                    ) {
                        Icon(
                            imageVector = if (isMinimalMode) Icons.Outlined.Dashboard else Icons.Outlined.FormatListBulleted,
                            contentDescription = if (isMinimalMode) "نمای جامع" else "نمای مینیمال",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .testTag("minimal_snackbar_host")
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    actionColor = MaterialTheme.colorScheme.primary,
                    actionContentColor = MaterialTheme.colorScheme.primary
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddNewTask,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "افزودن وظیفه با جزئیات"
                    )
                },
                text = {
                    Text(
                        text = "وظیفه جدید",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .pressScaleEffect(pressedScale = 0.92f)
                    .testTag("minimal_fab_add")
            )
        },
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            MinimalTaskList(
                tasks = allTasks,
                onToggleTask = { task, completed ->
                    viewModel.toggleTaskCompletion(task, completed)
                },
                onClickTask = onEditTask,
                onDeleteTask = handleDeleteWithUndo,
                onQuickAddTask = { title ->
                    viewModel.quickAddTask(title)
                },
                onAiAddTask = { text ->
                    viewModel.createTaskWithGemini(text)
                },
                isAiAnalyzing = isAiTaskCreating,
                selectedStatus = selectedStatus,
                onStatusFilterChange = { newStatus ->
                    viewModel.setStatusFilter(newStatus)
                },
                lazyListState = lazyListState,
                showQuickAddBar = true,
                showHeader = true
            )
        }

        if (showVoiceToTaskDialog) {
            VoiceToTaskDialog(
                isOpen = showVoiceToTaskDialog,
                onDismiss = { showVoiceToTaskDialog = false },
                onSaveTask = { task -> viewModel.saveTask(task) },
                onOpenManualEdit = onEditTask
            )
        }
    }
}
