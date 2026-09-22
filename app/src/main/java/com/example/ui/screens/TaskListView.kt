package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.ui.TaskViewModel
import com.example.ui.components.EmptyTasksState
import com.example.ui.components.TaskItemCard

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
    val isTwoColumn by viewModel.isTwoColumnLayout.collectAsState()

    val categories = listOf("همه", "کاری", "شخصی", "تحصیلی", "خرید", "سلامت", "عمومی")

    val filteredTasks = remember(allTasks, searchQuery, selectedCategory) {
        allTasks.filter { task ->
            val matchesQuery = searchQuery.isBlank() ||
                    task.title.contains(searchQuery, ignoreCase = true) ||
                    task.description.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "همه" || selectedCategory == null || task.category == selectedCategory
            matchesQuery && matchesCat
        }
    }

    val today = remember { JalaliCalendar.now() }
    val todayTasks = remember(filteredTasks) {
        filteredTasks.filter { it.dueDateJalali == today.formatNumeric(false) }
    }
    val otherTasks = remember(filteredTasks) {
        filteredTasks.filter { it.dueDateJalali != today.formatNumeric(false) }
    }

    val lazyListState = rememberLazyListState()
    val gridState = rememberLazyGridState()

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
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "تسک‌یار",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "امروز: ${today.formatDetailed()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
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
        },
        floatingActionButton = {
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
        },
        floatingActionButtonPosition = FabPosition.End,
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("جستجو در تمام وظایف...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "جستجو") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "پاک کردن")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_tasks_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category Filter Chips
            ScrollableTabRow(
                selectedTabIndex = categories.indexOf(selectedCategory).coerceAtLeast(0),
                edgePadding = 0.dp,
                divider = {},
                indicator = {},
                modifier = Modifier.fillMaxWidth()
            ) {
                categories.forEach { cat ->
                    val isSelected = (selectedCategory == cat)
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.setCategoryFilter(cat) },
                        label = { Text(cat, fontSize = 12.sp) },
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredTasks.isEmpty()) {
                EmptyTasksState(
                    title = if (searchQuery.isNotBlank()) "هیچ نتیجه‌ای یافت نشد" else "وظیفه‌ای وجود ندارد",
                    subtitle = if (searchQuery.isNotBlank()) "عبارت جستجوی دیگری را امتحان کنید" else "با دکمه + اولین وظیفه خود را اضافه کنید"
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
                            onToggleCompleted = { viewModel.toggleTaskCompletion(task, it) },
                            onClick = { onEditTask(task) },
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
                                onToggleCompleted = { viewModel.toggleTaskCompletion(task, it) },
                                onClick = { onEditTask(task) },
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
                                onToggleCompleted = { viewModel.toggleTaskCompletion(task, it) },
                                onClick = { onEditTask(task) },
                                onDelete = { viewModel.deleteTask(task) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }
}

