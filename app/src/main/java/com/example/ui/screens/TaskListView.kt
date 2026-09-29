package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.PersianHolidays
import com.example.data.*
import com.example.ui.MainTab
import com.example.ui.TaskStatusFilter
import com.example.ui.TaskViewModel
import com.example.sync.SyncState
import com.example.ui.components.DailyPulseWidget
import com.example.ui.components.EmptyTasksState
import com.example.ui.components.FocusModeBanner
import com.example.ui.components.FocusModeEmptyState
import com.example.ui.components.GMTaskBrandHeader
import com.example.ui.components.GeminiSmartTaskInputBar
import com.example.ui.components.MinimalTaskList
import com.example.ui.components.TaskItemCard
import com.example.ui.components.VoiceToTaskDialog
import com.example.ui.theme.*
import com.example.ui.util.*

@Immutable
private data class CategoryItem(val name: String, val icon: ImageVector, val color: Color)

@OptIn(ExperimentalMaterial3Api::class)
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
    val allTasks by viewModel.allTasks.collectAsState()
    val allCategories by viewModel.allCategories.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsState()
    val selectedStatus by viewModel.selectedStatusFilter.collectAsState()
    val sortOrder by viewModel.taskSortOrder.collectAsState()
    val isTwoColumn by viewModel.isTwoColumnLayout.collectAsState()
    val isFocusMode by viewModel.isFocusMode.collectAsState()
    val isMinimalMode by viewModel.isMinimalMode.collectAsState()
    val isAiTaskCreating by viewModel.isAiTaskCreating.collectAsState()
    val lastAiCreatedTask by viewModel.lastAiCreatedTask.collectAsState()
    val visibleTaskLimit by viewModel.visibleTaskLimit.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()

    // Driven by the ViewModel so the screen rolls over at midnight instead of freezing on the
    // date the composable was first shown.
    val today by viewModel.today.collectAsState()
    val todayDateStr = remember(today) { today.formatNumeric(false) }

    // Today specific stats
    val rawTodayTasks = remember(allTasks, todayDateStr) {
        allTasks.filter { it.dueDateJalali == todayDateStr }
    }
    val todayCompletedCount = remember(rawTodayTasks) { rawTodayTasks.count { it.isCompleted } }
    val todayTotalCount = rawTodayTasks.size

    // Focus Mode Tasks: strictly High Priority (HIGH & URGENT) and Due Today
    val rawFocusTodayTasks = remember(allTasks, todayDateStr) {
        allTasks.filter { task ->
            task.dueDateJalali == todayDateStr &&
            (task.priority == TaskPriority.HIGH || task.priority == TaskPriority.URGENT)
        }
    }
    val focusCompletedCount = remember(rawFocusTodayTasks) { rawFocusTodayTasks.count { it.isCompleted } }
    val focusTotalCount = rawFocusTodayTasks.size

    val categoryList = remember(allCategories) {
        val predefined = TaskCategories.ALL_CATEGORIES.map { cat ->
            CategoryItem(cat.titleFa, cat.icon, cat.color)
        }
        val custom = allCategories
            .filter { catName -> predefined.none { it.name.equals(catName, ignoreCase = true) } }
            .map { catName ->
                CategoryItem(catName, Icons.Default.Label, CategoryGeneral)
            }
        listOf(CategoryItem("همه", Icons.Default.Apps, PrimaryBlue)) + predefined + custom
    }

    val dailyCategoryCounts = remember(allTasks, todayDateStr) {
        val todayAll = allTasks.filter { it.dueDateJalali == todayDateStr }
        val map = mutableMapOf<String, Int>()
        map["همه"] = todayAll.size
        todayAll.forEach { task ->
            map[task.category] = (map[task.category] ?: 0) + 1
        }
        map
    }

    val filteredTasks = remember(allTasks, searchQuery, selectedCategory, selectedStatus, isFocusMode, todayDateStr) {
        if (isFocusMode) {
            allTasks.filter { task ->
                val isDueToday = task.dueDateJalali == todayDateStr
                val isHighPriority = task.priority == TaskPriority.HIGH || task.priority == TaskPriority.URGENT
                val matchesStatus = when (selectedStatus) {
                    TaskStatusFilter.ALL -> true
                    TaskStatusFilter.PENDING -> !task.isCompleted
                    TaskStatusFilter.COMPLETED -> task.isCompleted
                }
                isDueToday && isHighPriority && matchesStatus
            }
        } else {
            allTasks.filter { task ->
                val matchesQuery = searchQuery.isBlank() ||
                        com.example.calendar.PersianText.matchesSearch(task.title, searchQuery) ||
                        com.example.calendar.PersianText.matchesSearch(task.description, searchQuery) ||
                        com.example.calendar.PersianText.matchesSearch(task.category, searchQuery)
                val matchesCat = selectedCategory == "همه" || selectedCategory == null || task.category == selectedCategory
                val matchesStatus = when (selectedStatus) {
                    TaskStatusFilter.ALL -> true
                    TaskStatusFilter.PENDING -> !task.isCompleted
                    TaskStatusFilter.COMPLETED -> task.isCompleted
                }
                matchesQuery && matchesCat && matchesStatus
            }
        }
    }

    // Windowed / Paged items to maintain 60fps and low memory overhead
    val visibleTasks = remember(filteredTasks, visibleTaskLimit) {
        filteredTasks.take(visibleTaskLimit)
    }
    val hasMoreTasks = filteredTasks.size > visibleTaskLimit

    val todayTasks = remember(visibleTasks, todayDateStr, isFocusMode, sortOrder) {
        val base = if (isFocusMode) visibleTasks else visibleTasks.filter { it.dueDateJalali == todayDateStr }
        when (sortOrder) {
            TaskSortOrder.CATEGORY -> base.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.category }
                    .thenByDescending { it.priority.level }
                    .thenBy { it.dueTime ?: "99:99" }
            )
            TaskSortOrder.TIME -> base.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.dueTime ?: "99:99" }
                    .thenByDescending { it.priority.level }
            )
            TaskSortOrder.PRIORITY -> base.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.priority.level }
                    .thenBy { it.dueTime ?: "99:99" }
            )
            TaskSortOrder.DEFAULT -> base
        }
    }
    val otherTasks = remember(visibleTasks, todayDateStr, isFocusMode, sortOrder) {
        val base = if (isFocusMode) emptyList() else visibleTasks.filter { it.dueDateJalali != todayDateStr }
        when (sortOrder) {
            TaskSortOrder.CATEGORY -> base.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.category }
                    .thenBy { it.dueDateJalali }
                    .thenByDescending { it.priority.level }
            )
            else -> base
        }
    }

    val lazyListState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var showVoiceToTaskDialog by remember { mutableStateOf(false) }

    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var recurringTaskToDelete by remember { mutableStateOf<TaskEntity?>(null) }
    val recurringNotification by viewModel.recurringNotification.collectAsState()

    LaunchedEffect(recurringNotification) {
        recurringNotification?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.dismissRecurringNotification()
        }
    }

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

    val handleTaskDeleteRequest: (TaskEntity) -> Unit = { task ->
        if (task.recurrence != TaskRecurrence.NONE) {
            recurringTaskToDelete = task
        } else {
            handleDeleteWithUndo(task)
        }
    }

    var selectedTaskIds by remember { mutableStateOf(setOf<Long>()) }
    val isSelectionMode = selectedTaskIds.isNotEmpty()
    var showBatchDeleteConfirmDialog by remember { mutableStateOf(false) }

    // Infinite Scrolling trigger for List mode
    val shouldLoadMoreList by remember {
        derivedStateOf {
            val layoutInfo = lazyListState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 4
        }
    }

    // Infinite Scrolling trigger for Grid mode
    val shouldLoadMoreGrid by remember {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 6
        }
    }

    LaunchedEffect(shouldLoadMoreList, isTwoColumn, hasMoreTasks) {
        if (!isTwoColumn && shouldLoadMoreList && hasMoreTasks) {
            viewModel.loadMoreTasks()
        }
    }

    LaunchedEffect(shouldLoadMoreGrid, isTwoColumn, hasMoreTasks) {
        if (isTwoColumn && shouldLoadMoreGrid && hasMoreTasks) {
            viewModel.loadMoreTasks()
        }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedTaskIds = emptySet()
    }

    val isFabExpanded by remember {
        derivedStateOf {
            if (isTwoColumn) {
                gridState.firstVisibleItemIndex == 0
            } else {
                lazyListState.firstVisibleItemIndex == 0
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (isFocusMode) {
            // Blurred background ambient glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blur(36.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            radius = 900f
                        )
                    )
            )

            // Frosted glass calming scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (MaterialTheme.colorScheme.surface.luminance() > 0.5f)
                            Color.White.copy(alpha = 0.45f)
                        else
                            Color.Black.copy(alpha = 0.40f)
                    )
            )
        }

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
                        actionColor = MaterialTheme.colorScheme.primary,
                        actionContentColor = MaterialTheme.colorScheme.primary
                    )
                }
            },
            topBar = {
                if (isSelectionMode) {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = { selectedTaskIds = emptySet() },
                                modifier = Modifier.testTag("btn_close_selection")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "لغو انتخاب")
                            }
                        },
                        title = {
                            Text(
                                text = "${selectedTaskIds.size} مورد انتخاب شده",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        actions = {
                            val allFilteredIds = remember(filteredTasks) { filteredTasks.map { it.id }.toSet() }
                            val isAllSelected = allFilteredIds.isNotEmpty() && selectedTaskIds.containsAll(allFilteredIds)
                            IconButton(
                                onClick = {
                                    selectedTaskIds = if (isAllSelected) emptySet() else allFilteredIds
                                },
                                modifier = Modifier.testTag("btn_select_all")
                            ) {
                                Icon(
                                    imageVector = if (isAllSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                                    contentDescription = if (isAllSelected) "لغو انتخاب همه" else "انتخاب همه"
                                )
                            }

                            IconButton(
                                onClick = {
                                    val selectedTasks = allTasks.filter { it.id in selectedTaskIds }
                                    viewModel.batchSetCompleted(selectedTasks, true)
                                    selectedTaskIds = emptySet()
                                },
                                modifier = Modifier.testTag("btn_batch_complete")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = "تکمیل وظایف انتخاب‌شده",
                                    tint = LowEmerald
                                )
                            }

                            IconButton(
                                onClick = {
                                    val selectedTasks = allTasks.filter { it.id in selectedTaskIds }
                                    viewModel.batchSetCompleted(selectedTasks, false)
                                    selectedTaskIds = emptySet()
                                },
                                modifier = Modifier.testTag("btn_batch_pending")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RemoveDone,
                                    contentDescription = "علامت‌گذاری به عنوان در انتظار"
                                )
                            }

                            IconButton(
                                onClick = { showBatchDeleteConfirmDialog = true },
                                modifier = Modifier.testTag("btn_batch_delete")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "حذف وظایف انتخاب‌شده",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                } else {
                    CenterAlignedTopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleFocusMode()
                                },
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .testTag("btn_focus_mode_toggle")
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isFocusMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isFocusMode) Icons.Default.FilterCenterFocus else Icons.Outlined.CenterFocusWeak,
                                            contentDescription = if (isFocusMode) "خروج از حالت تمرکز" else "ورود به حالت تمرکز",
                                            tint = if (isFocusMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        },
                        title = {
                            val todayHoliday = remember { PersianHolidays.getTodayHoliday() }
                            val isTodayFriday = remember(today) { PersianHolidays.isFriday(today.year, today.month, today.day) }

                            if (isFocusMode) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "حالت تمرکز عمیق",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "فقط اولویت بالا • موعد امروز",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                                    )
                                }
                            } else {
                                GMTaskBrandHeader(
                                    subtitle = today.formatDetailed(),
                                    holidayTitle = todayHoliday?.title,
                                    isFriday = isTodayFriday,
                                    onBrandClick = onOpenSettings
                                )
                            }
                        },
                        actions = {
                            // Quick Cloud Sync button
                            val isSyncing = (syncStatus.state == SyncState.SYNCING)
                            val infiniteTransition = rememberInfiniteTransition(label = "sync_spin")
                            val spinAngle by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = 360f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1000, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                ),
                                label = "sync_angle"
                            )

                            IconButton(
                                onClick = { viewModel.syncNow() },
                                enabled = !isSyncing,
                                modifier = Modifier.testTag("btn_quick_cloud_sync")
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = when (syncStatus.state) {
                                        SyncState.SYNCING -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                                        SyncState.SUCCESS -> Color(0xFFD1FAE5)
                                        SyncState.ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
                                        SyncState.IDLE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = when (syncStatus.state) {
                                                SyncState.SYNCING -> Icons.Default.Sync
                                                SyncState.SUCCESS -> Icons.Default.CloudDone
                                                SyncState.ERROR -> Icons.Default.CloudOff
                                                SyncState.IDLE -> Icons.Default.CloudSync
                                            },
                                            contentDescription = "همگام‌سازی ابری فایربیس",
                                            tint = when (syncStatus.state) {
                                                SyncState.SYNCING -> MaterialTheme.colorScheme.primary
                                                SyncState.SUCCESS -> Color(0xFF059669)
                                                SyncState.ERROR -> MaterialTheme.colorScheme.error
                                                SyncState.IDLE -> MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier
                                                .size(20.dp)
                                                .then(
                                                    if (isSyncing) Modifier.rotate(spinAngle) else Modifier
                                                )
                                        )
                                    }
                                }
                            }

                            // Quick 1-Col / 2-Col layout switcher
                            IconButton(
                                onClick = {
                                    viewModel.setTwoColumnLayout(!isTwoColumn)
                                },
                                modifier = Modifier.testTag("btn_toggle_column_layout")
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isTwoColumn) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                                            contentDescription = if (isTwoColumn) "نمای فهرستی" else "نمای شبکه‌ای دو ستونه",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Minimal LazyColumn View Mode switcher
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleMinimalMode()
                                },
                                modifier = Modifier.testTag("btn_toggle_minimal_mode")
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isMinimalMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isMinimalMode) Icons.Default.FormatListBulleted else Icons.Outlined.Checklist,
                                            contentDescription = if (isMinimalMode) "خروج از نمای مینیمال" else "نمای مینیمال با LazyColumn",
                                            tint = if (isMinimalMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            if (onOpenTaskCrudManager != null) {
                                IconButton(
                                    onClick = onOpenTaskCrudManager,
                                    modifier = Modifier.testTag("btn_open_crud_manager")
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.ChecklistRtl,
                                                contentDescription = "مدیریت پیشرفته وظایف (CRUD)",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("btn_open_settings")
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Settings,
                                            contentDescription = "تنظیمات برنامه",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = if (isFocusMode) Color.Transparent else MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            floatingActionButton = {
                if (isSelectionMode) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("batch_action_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val selectedTasks = allTasks.filter { it.id in selectedTaskIds }
                                    viewModel.batchSetCompleted(selectedTasks, true)
                                    selectedTaskIds = emptySet()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LowEmerald,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("btn_bottom_batch_complete")
                            ) {
                                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تکمیل (${selectedTaskIds.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    val selectedTasks = allTasks.filter { it.id in selectedTaskIds }
                                    viewModel.batchSetCompleted(selectedTasks, false)
                                    selectedTaskIds = emptySet()
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("btn_bottom_batch_pending")
                            ) {
                                Icon(Icons.Default.RemoveDone, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("در انتظار", fontSize = 12.sp)
                            }

                            Button(
                                onClick = { showBatchDeleteConfirmDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("btn_bottom_batch_delete")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("حذف", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = { showVoiceToTaskDialog = true },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .pressScaleEffect(pressedScale = 0.92f)
                                .testTag("fab_voice_task")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "ثبت صوتی وظیفه با هوش مصنوعی"
                            )
                        }

                        ExtendedFloatingActionButton(
                            onClick = onAddNewTask,
                            expanded = isFabExpanded,
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "افزودن وظیفه"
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
                                .testTag("fab_add_task")
                        )
                    }
                }
            },
            floatingActionButtonPosition = if (isSelectionMode) FabPosition.Center else FabPosition.End,
            modifier = Modifier.fillMaxSize()
        ) { padding ->
            if (isMinimalMode && !isFocusMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    MinimalTaskList(
                        tasks = filteredTasks,
                        onToggleTask = { task, completed ->
                            if (isSelectionMode) {
                                selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                            } else {
                                viewModel.toggleTaskCompletion(task, completed)
                            }
                        },
                        onClickTask = { task ->
                            if (isSelectionMode) {
                                selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                            } else {
                                onEditTask(task)
                            }
                        },
                        onDeleteTask = { task -> handleTaskDeleteRequest(task) },
                        onQuickAddTask = { title -> viewModel.quickAddTask(title) },
                        onAiAddTask = { text -> viewModel.createTaskWithGemini(text) },
                        isAiAnalyzing = isAiTaskCreating,
                        selectedStatus = selectedStatus,
                        onStatusFilterChange = { newStatus -> viewModel.setStatusFilter(newStatus) },
                        lazyListState = lazyListState,
                        showQuickAddBar = true,
                        showHeader = true
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 14.dp)
                ) {
                if (isFocusMode) {
                    FocusModeBanner(
                        taskCount = focusTotalCount,
                        completedCount = focusCompletedCount,
                        onExitFocusMode = { viewModel.setFocusMode(false) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                } else {
                    // Smart Natural Language Task Input Field powered by Gemini AI
                    if (searchQuery.isBlank()) {
                        GeminiSmartTaskInputBar(
                            isAnalyzing = isAiTaskCreating,
                            onSubmitInput = { input ->
                                viewModel.createTaskWithGemini(input)
                            },
                            lastCreatedTask = lastAiCreatedTask,
                            onDismissFeedback = { viewModel.clearAiCreationFeedback() },
                            onEditCreatedTask = { task -> onEditTask(task) },
                            onOpenVoiceInput = { showVoiceToTaskDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Ultra Slim AI Recommendation Pill Widget (Takes minimal ~42dp space)
                    if (searchQuery.isBlank()) {
                        val dailyPulse by viewModel.dailyPulse.collectAsState()
                        val isDailyPulseLoading by viewModel.isDailyPulseLoading.collectAsState()

                        DailyPulseWidget(
                            dailyPulse = dailyPulse,
                            isLoading = isDailyPulseLoading,
                            onRefresh = { viewModel.refreshDailyPulse() },
                            onDeadlineClick = { taskId ->
                                val task = allTasks.find { it.id == taskId }
                                if (task != null) {
                                    onEditTask(task)
                                }
                            },
                            onAddNewTask = onAddNewTask,
                            onOpenAiAssistant = onOpenAiAssistant,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Compact Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("جستجو در وظایف...", fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "جستجو",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "پاک کردن", modifier = Modifier.size(16.dp))
                                }
                            } else {
                                IconButton(
                                    onClick = { showVoiceToTaskDialog = true },
                                    modifier = Modifier.testTag("search_mic_btn")
                                ) {
                                    Icon(
                                        Icons.Default.Mic,
                                        contentDescription = "ثبت صوتی وظیفه",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 52.dp)
                            .testTag("search_tasks_input")
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Status Filter Row (همه / در انتظار / انجام‌شده)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TaskStatusFilter.entries.forEach { status ->
                        val isSelected = (selectedStatus == status)
                        val count = when (status) {
                            TaskStatusFilter.ALL -> allTasks.size
                            TaskStatusFilter.PENDING -> allTasks.count { !it.isCompleted }
                            TaskStatusFilter.COMPLETED -> allTasks.count { it.isCompleted }
                        }

                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setStatusFilter(status)
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = status.titleFa,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    AnimatedContent(
                                        targetState = count,
                                        transitionSpec = {
                                            slideInVertically { it / 2 } + fadeIn() togetherWith slideOutVertically { -it / 2 } + fadeOut()
                                        },
                                        label = "statusCount_${status.name}"
                                    ) { c ->
                                        Text(
                                            text = "($c)",
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .pressScaleEffect(0.96f)
                        )
                    }
                }

                if (!isFocusMode) {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Category Filter & Sort Chips Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Sort by Category Toggle Chip
                        val isSortedByCategory = (sortOrder == TaskSortOrder.CATEGORY)
                        FilterChip(
                            selected = isSortedByCategory,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleCategorySorting()
                            },
                            label = {
                                Text(
                                    text = if (isSortedByCategory) "مرتب‌شده با دسته‌بندی" else "مرتب‌سازی دسته‌ای",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSortedByCategory) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Sort,
                                    contentDescription = "مرتب‌سازی براساس دسته‌بندی",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isSortedByCategory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .pressScaleEffect(0.96f)
                                .testTag("sort_by_category_chip")
                        )

                        VerticalDivider(
                            modifier = Modifier
                                .height(20.dp)
                                .padding(horizontal = 2.dp)
                        )

                        // Category Filter Chips with Color Tagging and Daily Task Counts
                        categoryList.forEach { cat ->
                            val isSelected = (selectedCategory == cat.name)
                            val count = dailyCategoryCounts[cat.name] ?: 0
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setCategoryFilter(cat.name)
                                },
                                label = {
                                    Text(
                                        text = "${cat.name} ($count)",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    if (cat.name == "همه") {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(cat.color, CircleShape)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .pressScaleEffect(0.96f)
                                    .testTag("filter_chip_${cat.name}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Task Content Area (List or 2-Column Grid with Windowed Pagination)
                if (filteredTasks.isEmpty()) {
                    if (isFocusMode) {
                        FocusModeEmptyState(
                            onExitFocusMode = { viewModel.setFocusMode(false) },
                            onAddNewTask = onAddNewTask
                        )
                    } else {
                        EmptyTasksState(
                            title = if (searchQuery.isNotBlank()) "هیچ نتیجه‌ای یافت نشد" else "وظیفه‌ای ثبت نشده است",
                            subtitle = if (searchQuery.isNotBlank()) "عبارت جستجوی دیگری را امتحان کنید" else "با دکمه زیر اولین وظیفه خود را اضافه کنید",
                            actionText = if (searchQuery.isBlank()) "افزودن وظیفه جدید" else null,
                            onActionClick = if (searchQuery.isBlank()) onAddNewTask else null
                        )
                    }
                } else if (isTwoColumn) {
                    // Professional 2-Column Grid Layout with Spanned Category Headers and Infinite Scroll
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (todayTasks.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = if (isFocusMode) "کارهای مهم امروز (${todayTasks.size})" else "وظایف امروز (${todayTasks.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            items(todayTasks, key = { it.id }) { task ->
                                TaskItemCard(
                                    task = task,
                                    isSelected = task.id in selectedTaskIds,
                                    isSelectionMode = isSelectionMode,
                                    isGrid = true,
                                    modifier = Modifier.animateItem(),
                                    onToggleCompleted = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            viewModel.toggleTaskCompletion(task, it)
                                        }
                                    },
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            onEditTask(task)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                    },
                                    onDelete = { handleTaskDeleteRequest(task) }
                                )
                            }
                        }

                        if (otherTasks.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = "سایر وظایف (${otherTasks.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                )
                            }
                            items(otherTasks, key = { it.id }) { task ->
                                TaskItemCard(
                                    task = task,
                                    isSelected = task.id in selectedTaskIds,
                                    isSelectionMode = isSelectionMode,
                                    isGrid = true,
                                    modifier = Modifier.animateItem(),
                                    onToggleCompleted = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            viewModel.toggleTaskCompletion(task, it)
                                        }
                                    },
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            onEditTask(task)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                    },
                                    onDelete = { handleTaskDeleteRequest(task) }
                                )
                            }
                        }

                        // Infinite Scrolling / Pagination Footer
                        if (hasMoreTasks) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                        .clickable { viewModel.loadMoreTasks() }
                                        .testTag("btn_load_more_grid")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "نمایش ${visibleTasks.size} از ${filteredTasks.size} • بارگذاری خودکار موارد بیشتر",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        } else if (filteredTasks.size > TaskViewModel.INITIAL_PAGE_SIZE) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = "تمامی ${filteredTasks.size} وظیفه نمایش داده شده است",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                )
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(76.dp))
                        }
                    }
                } else {
                    // Standard Single Column List Layout with Infinite Scrolling
                    LazyColumn(
                        state = lazyListState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (todayTasks.isNotEmpty()) {
                            item {
                                Text(
                                    text = if (isFocusMode) "کارهای مهم امروز (${todayTasks.size})" else "وظایف امروز (${todayTasks.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            items(todayTasks, key = { it.id }) { task ->
                                TaskItemCard(
                                    task = task,
                                    isSelected = task.id in selectedTaskIds,
                                    isSelectionMode = isSelectionMode,
                                    isGrid = false,
                                    modifier = Modifier.animateItem(),
                                    onToggleCompleted = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            viewModel.toggleTaskCompletion(task, it)
                                        }
                                    },
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            onEditTask(task)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                    },
                                    onDelete = { handleTaskDeleteRequest(task) }
                                )
                            }
                        }

                        if (otherTasks.isNotEmpty()) {
                            item {
                                Text(
                                    text = "سایر وظایف (${otherTasks.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                                )
                            }
                            items(otherTasks, key = { it.id }) { task ->
                                TaskItemCard(
                                    task = task,
                                    isSelected = task.id in selectedTaskIds,
                                    isSelectionMode = isSelectionMode,
                                    isGrid = false,
                                    modifier = Modifier.animateItem(),
                                    onToggleCompleted = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            viewModel.toggleTaskCompletion(task, it)
                                        }
                                    },
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                        } else {
                                            onEditTask(task)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id
                                    },
                                    onDelete = { handleTaskDeleteRequest(task) }
                                )
                            }
                        }

                        // Infinite Scrolling / Pagination Footer
                        if (hasMoreTasks) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                        .clickable { viewModel.loadMoreTasks() }
                                        .testTag("btn_load_more_list")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "نمایش ${visibleTasks.size} از ${filteredTasks.size} • بارگذاری خودکار موارد بیشتر",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        } else if (filteredTasks.size > TaskViewModel.INITIAL_PAGE_SIZE) {
                            item {
                                Text(
                                    text = "تمامی ${filteredTasks.size} وظیفه نمایش داده شده است",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(76.dp)) }
                    }
                }
            }
            }
        }
    }

    if (showBatchDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "حذف گروهی وظایف",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "آیا از حذف ${selectedTaskIds.size} وظیفه انتخاب‌شده اطمینان دارید؟ این عملیات غیرقابل بازگشت است.",
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tasksToDelete = allTasks.filter { it.id in selectedTaskIds }
                        viewModel.batchDeleteTasks(tasksToDelete)
                        selectedTaskIds = emptySet()
                        showBatchDeleteConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("btn_confirm_batch_delete")
                ) {
                    Text("حذف ${selectedTaskIds.size} وظیفه", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showBatchDeleteConfirmDialog = false },
                    modifier = Modifier.testTag("btn_cancel_batch_delete")
                ) {
                    Text("انصراف")
                }
            }
        )
    }

    if (recurringTaskToDelete != null) {
        val target = recurringTaskToDelete!!
        AlertDialog(
            onDismissRequest = { recurringTaskToDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Repeat,
                    contentDescription = null,
                    tint = AccentTeal,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "حذف وظیفه تکرارشونده",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "وظیفه «${target.title}» دارای تکرار خودکار است.\nمایلید فقط همین نوبت حذف شود یا تمام وظایف این سری تکرار؟",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTaskWithSeriesOption(target, deleteEntireSeries = true)
                        recurringTaskToDelete = null
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("تمام وظایف این سری تکرار حذف شدند")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("btn_delete_entire_recurring_series")
                ) {
                    Text("حذف تمام سری تکرار", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { recurringTaskToDelete = null }
                    ) {
                        Text("انصراف", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            handleDeleteWithUndo(target)
                            recurringTaskToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("btn_delete_single_occurrence")
                    ) {
                        Text("فقط این نوبت", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        )
    }

    if (showVoiceToTaskDialog) {
        VoiceToTaskDialog(
            isOpen = showVoiceToTaskDialog,
            onDismiss = { showVoiceToTaskDialog = false },
            onSaveTask = { task ->
                viewModel.saveTask(task)
            },
            onOpenManualEdit = onEditTask,
            onVoiceCommandCaptured = { text ->
                viewModel.addRecentVoiceCommand(text)
            }
        )
    }
}
