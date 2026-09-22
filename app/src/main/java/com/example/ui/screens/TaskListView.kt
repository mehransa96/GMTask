package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.ui.TaskStatusFilter
import com.example.ui.TaskViewModel
import com.example.ui.components.EmptyTasksState
import com.example.ui.components.TaskItemCard
import com.example.ui.components.VoiceToTaskDialog
import com.example.ui.theme.*

private data class CategoryItem(val name: String, val icon: ImageVector, val color: Color)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListView(
    viewModel: TaskViewModel,
    onEditTask: (TaskEntity) -> Unit,
    onAddNewTask: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allTasks by viewModel.allTasks.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsState()
    val selectedStatus by viewModel.selectedStatusFilter.collectAsState()
    val isTwoColumn by viewModel.isTwoColumnLayout.collectAsState()

    val today = remember { JalaliCalendar.now() }
    val todayDateStr = remember { today.formatNumeric(false) }

    // Today specific stats
    val rawTodayTasks = remember(allTasks, todayDateStr) {
        allTasks.filter { it.dueDateJalali == todayDateStr }
    }
    val todayCompletedCount = remember(rawTodayTasks) { rawTodayTasks.count { it.isCompleted } }
    val todayTotalCount = rawTodayTasks.size
    val todayProgress = remember(todayCompletedCount, todayTotalCount) {
        if (todayTotalCount > 0) todayCompletedCount.toFloat() / todayTotalCount.toFloat() else 0f
    }

    val categoryList = remember {
        listOf(
            CategoryItem("همه", Icons.Default.Apps, PrimaryBlue),
            CategoryItem("کاری", Icons.Default.WorkOutline, CategoryWork),
            CategoryItem("شخصی", Icons.Default.PersonOutline, CategoryPersonal),
            CategoryItem("تحصیلی", Icons.Default.School, CategoryStudy),
            CategoryItem("خرید", Icons.Default.ShoppingCart, CategoryShopping),
            CategoryItem("سلامت", Icons.Default.FavoriteBorder, CategoryHealth),
            CategoryItem("عمومی", Icons.Default.Label, CategoryGeneral)
        )
    }

    val filteredTasks = remember(allTasks, searchQuery, selectedCategory, selectedStatus) {
        allTasks.filter { task ->
            val matchesQuery = searchQuery.isBlank() ||
                    task.title.contains(searchQuery, ignoreCase = true) ||
                    task.description.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "همه" || selectedCategory == null || task.category == selectedCategory
            val matchesStatus = when (selectedStatus) {
                TaskStatusFilter.ALL -> true
                TaskStatusFilter.PENDING -> !task.isCompleted
                TaskStatusFilter.COMPLETED -> task.isCompleted
            }
            matchesQuery && matchesCat && matchesStatus
        }
    }

    val todayTasks = remember(filteredTasks, todayDateStr) {
        filteredTasks.filter { it.dueDateJalali == todayDateStr }
    }
    val otherTasks = remember(filteredTasks, todayDateStr) {
        filteredTasks.filter { it.dueDateJalali != todayDateStr }
    }

    val lazyListState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var showVoiceToTaskDialog by remember { mutableStateOf(false) }

    val haptic = LocalHapticFeedback.current
    var selectedTaskIds by remember { mutableStateOf(setOf<Long>()) }
    val isSelectionMode = selectedTaskIds.isNotEmpty()
    var showBatchDeleteConfirmDialog by remember { mutableStateOf(false) }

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

    Scaffold(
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
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "تسک‌یار",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = today.formatDetailed(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showVoiceToTaskDialog = true },
                            modifier = Modifier.testTag("btn_voice_to_task")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "ثبت صوتی وظیفه",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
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
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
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
                        modifier = Modifier.testTag("fab_voice_task")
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
                        modifier = Modifier.testTag("fab_add_task")
                    )
                }
            }
        },
        floatingActionButtonPosition = if (isSelectionMode) FabPosition.Center else FabPosition.End,
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Today's Focus Hero Banner
            if (rawTodayTasks.isNotEmpty() && searchQuery.isBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (todayProgress >= 1f) LowEmerald.copy(alpha = 0.15f)
                                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (todayProgress >= 1f) Icons.Default.CheckCircle else Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = if (todayProgress >= 1f) LowEmerald else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "تمرکز امروز",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = when {
                                            todayProgress >= 1f -> "عالیه! همه کارهای امروز انجام شد 🎉"
                                            todayProgress >= 0.5f -> "بیش از نیمی از راه رو رفتی، ادامه بده! ⚡"
                                            todayCompletedCount > 0 -> "شروع خوبی داشتی، متمرکز پیش برو 🎯"
                                            else -> "روزت رو با انجام اولین کار شروع کن ✨"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Completion Pill
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (todayProgress >= 1f) LowEmerald.copy(alpha = 0.15f)
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            ) {
                                Text(
                                    text = "$todayCompletedCount از $todayTotalCount",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (todayProgress >= 1f) LowEmerald else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Progress Bar
                        LinearProgressIndicator(
                            progress = { todayProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (todayProgress >= 1f) LowEmerald else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("جستجو در تمام وظایف...") },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "جستجو",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "پاک کردن")
                        }
                    } else {
                        IconButton(
                            onClick = { showVoiceToTaskDialog = true },
                            modifier = Modifier.testTag("search_mic_btn")
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = "ثبت صوتی وظیفه",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_tasks_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Status Filter Row (همه / در انتظار / انجام‌شده)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskStatusFilter.entries.forEach { status ->
                    val isSelected = (selectedStatus == status)
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.setStatusFilter(status) },
                        label = {
                            Text(
                                text = status.titleFa,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Category Filter Chips with Icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categoryList.forEach { cat ->
                    val isSelected = (selectedCategory == cat.name)
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.setCategoryFilter(cat.name) },
                        label = {
                            Text(
                                text = cat.name,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else cat.color.copy(alpha = 0.8f)
                            )
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredTasks.isEmpty()) {
                EmptyTasksState(
                    title = if (searchQuery.isNotBlank()) "هیچ نتیجه‌ای یافت نشد" else "وظیفه‌ای وجود ندارد",
                    subtitle = if (searchQuery.isNotBlank()) "عبارت جستجوی دیگری را امتحان کنید" else "با دکمه زیر اولین وظیفه خود را اضافه کنید",
                    actionText = if (searchQuery.isBlank()) "افزودن وظیفه جدید" else null,
                    onActionClick = if (searchQuery.isBlank()) onAddNewTask else null
                )
            } else if (isTwoColumn) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredTasks, key = { it.id }) { task ->
                        TaskItemCard(
                            task = task,
                            isSelected = task.id in selectedTaskIds,
                            isSelectionMode = isSelectionMode,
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
                            onDelete = { viewModel.deleteTask(task) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = lazyListState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (todayTasks.isNotEmpty()) {
                        item {
                            Text(
                                text = "وظایف امروز (${todayTasks.size})",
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
                                onDelete = { viewModel.deleteTask(task) },
                                modifier = Modifier.animateItem()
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
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                            )
                        }
                        items(otherTasks, key = { it.id }) { task ->
                            TaskItemCard(
                                task = task,
                                isSelected = task.id in selectedTaskIds,
                                isSelectionMode = isSelectionMode,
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
                                onDelete = { viewModel.deleteTask(task) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(76.dp)) }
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

    if (showVoiceToTaskDialog) {
        VoiceToTaskDialog(
            isOpen = showVoiceToTaskDialog,
            onDismiss = { showVoiceToTaskDialog = false },
            onSaveTask = { task ->
                viewModel.saveTask(task)
            },
            onOpenManualEdit = onEditTask
        )
    }
}


