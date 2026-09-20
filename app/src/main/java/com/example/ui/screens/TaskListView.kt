package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.util.rememberAppHaptic
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianOccasionsRepository
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.ui.TaskFilter
import com.example.ui.TaskSortOption
import com.example.ui.TaskTimeRange
import com.example.ui.components.CompactTaskItemCard
import com.example.ui.components.SwipeableTaskItem
import com.example.ui.theme.TaskCategoryRegistry

enum class TaskViewDisplayMode {
    LIST_SINGLE,     // نمای ۱ ستونه استاندارد
    GRID_TWO_COLUMN, // نمای ۲ ستونه فشرده با جزئیات کمتر
    CALENDAR         // تقویم ماهانه
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskListView(
    tasks: List<TaskEntity>,
    allTasks: List<TaskEntity> = tasks,
    allTasksCount: Int = allTasks.size,
    filter: TaskFilter,
    persianDigits: Boolean,
    onFilterChange: (
        category: String?,
        priority: TaskPriority?,
        showCompleted: Boolean?,
        search: String?,
        timeRange: TaskTimeRange?,
        sortOption: TaskSortOption?
    ) -> Unit,
    onResetFilter: () -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onAddNewTask: () -> Unit,
    onAddNewTaskWithPriority: ((TaskPriority?) -> Unit)? = null,
    onAddNewTaskForDate: ((JalaliDate) -> Unit)? = null
) {
    val today = remember { JalaliCalendar.now() }
    val haptic = rememberAppHaptic()
    val todayPersian = remember {
        val str = "${JalaliCalendar.getDayOfWeekName(today)}، ${today.day} ${today.monthName} ${today.year}"
        if (persianDigits) JalaliCalendar.toPersianDigits(str) else str
    }

    var displayMode by remember { mutableStateOf(TaskViewDisplayMode.LIST_SINGLE) }
    var isTwoColumnLayout by remember { mutableStateOf(false) }
    var isFilterPanelExpanded by remember { mutableStateOf(false) }
    var isSpeedDialOpen by remember { mutableStateOf(false) }

    // Calendar state for Monthly View
    var selectedCalendarDate by remember { mutableStateOf(today) }
    var calendarYear by remember { mutableStateOf(today.year) }
    var calendarMonth by remember { mutableStateOf(today.month) }

    val daysInMonth = remember(calendarYear, calendarMonth) {
        JalaliCalendar.getDaysInJalaliMonth(calendarYear, calendarMonth)
    }
    val firstDayWeekdayIndex = remember(calendarYear, calendarMonth) {
        JalaliCalendar.getDayOfWeekIndex(JalaliDate(calendarYear, calendarMonth, 1))
    }

    // Map of dates to tasks in this month
    val taskDatesMap = remember(allTasks, calendarYear, calendarMonth) {
        val monthPrefix = "%04d/%02d/".format(calendarYear, calendarMonth)
        allTasks.filter { it.dueDateJalali.startsWith(monthPrefix) }
            .groupBy { it.dueDateJalali }
    }

    // Tasks scheduled for selected date
    val selectedDateFormatted = remember(selectedCalendarDate) {
        "%04d/%02d/%02d".format(selectedCalendarDate.year, selectedCalendarDate.month, selectedCalendarDate.day)
    }
    val tasksForSelectedDate = remember(allTasks, selectedDateFormatted) {
        allTasks.filter { it.dueDateJalali == selectedDateFormatted }
    }

    val completedCount = tasks.count { it.isCompleted }
    val totalCount = tasks.size
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount else 0f

    val categories = remember {
        listOf("همه") + TaskCategoryRegistry.DEFAULT_CATEGORIES.map { it.name }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header with Persian Date & Status
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "برنامه و وظایف",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = todayPersian,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val compText = "$completedCount از $totalCount"
                                    Text(
                                        text = if (persianDigits) JalaliCalendar.toPersianDigits(compText) else compText,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (totalCount > 0) {
                            Spacer(modifier = Modifier.height(14.dp))
                            // Sleek Progress Bar
                            val progressPercent = (progress * 100).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "میزان پیشرفت کلی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (persianDigits) JalaliCalendar.toPersianDigits("$progressPercent%") else "$progressPercent%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                                shape = RoundedCornerShape(3.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                                        .background(
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // 2. View Mode Toggle (فقط ۲ حالت در بالا: وظایف و تقویم)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_view_mode_toggle"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1. Tasks View (وظایف)
                        val isTasksMode = displayMode == TaskViewDisplayMode.LIST_SINGLE || displayMode == TaskViewDisplayMode.GRID_TWO_COLUMN
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    haptic.onLightTick()
                                    displayMode = if (isTwoColumnLayout) TaskViewDisplayMode.GRID_TWO_COLUMN else TaskViewDisplayMode.LIST_SINGLE
                                }
                                .testTag("view_toggle_tasks_mode"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isTasksMode) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shadowElevation = if (isTasksMode) 2.dp else 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (isTasksMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "وظایف",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isTasksMode) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isTasksMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // 2. Calendar View (تقویم)
                        val isCalendarMode = displayMode == TaskViewDisplayMode.CALENDAR
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    haptic.onOpenCalendar()
                                    displayMode = TaskViewDisplayMode.CALENDAR
                                }
                                .testTag("view_toggle_calendar_mode"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCalendarMode) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shadowElevation = if (isCalendarMode) 2.dp else 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (isCalendarMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تقویم",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isCalendarMode) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isCalendarMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // ==========================================
            // LIST & GRID DISPLAY MODE CONTENT
            // ==========================================
            if (displayMode == TaskViewDisplayMode.LIST_SINGLE || displayMode == TaskViewDisplayMode.GRID_TWO_COLUMN) {
                // Progress Bar Card
                if (totalCount > 0) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "میزان پیشرفت کارهای روز",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val percent = (progress * 100).toInt()
                                    Text(
                                        text = if (persianDigits) "${JalaliCalendar.toPersianDigits(percent.toString())}٪" else "$percent%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }

                // Search Bar + 2-Column Grid Toggle + Professional Filter Trigger Button
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = filter.searchQuery,
                            onValueChange = {
                                onFilterChange(filter.category, filter.priority, filter.showCompletedOnly, it, filter.timeRange, filter.sortOption)
                            },
                            placeholder = { Text("جستجو در وظایف...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                            trailingIcon = {
                                if (filter.searchQuery.isNotBlank()) {
                                    IconButton(onClick = {
                                        onFilterChange(filter.category, filter.priority, filter.showCompletedOnly, "", filter.timeRange, filter.sortOption)
                                    }) {
                                        Icon(Icons.Default.Clear, contentDescription = "پاک کردن", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("task_search_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            singleLine = true
                        )

                        // 2-Column vs 1-Column Layout Mode Toggle (کنار فیلتر)
                        val isGridTwo = displayMode == TaskViewDisplayMode.GRID_TWO_COLUMN
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isGridTwo) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isGridTwo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.onLightTick()
                                    if (isGridTwo) {
                                        displayMode = TaskViewDisplayMode.LIST_SINGLE
                                        isTwoColumnLayout = false
                                    } else {
                                        displayMode = TaskViewDisplayMode.GRID_TWO_COLUMN
                                        isTwoColumnLayout = true
                                    }
                                }
                                .testTag("btn_toggle_two_column")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isGridTwo) Icons.Default.GridView else Icons.Default.FormatListBulleted,
                                    contentDescription = if (isGridTwo) "حالت ۲ ستونه فعال" else "تغییر به حالت ۲ ستونه",
                                    tint = if (isGridTwo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Professional Filter Button with Active Badge
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isFilterPanelExpanded || filter.activeFiltersCount > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (filter.activeFiltersCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clickable { isFilterPanelExpanded = !isFilterPanelExpanded }
                                .testTag("btn_toggle_filters")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (filter.activeFiltersCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text(text = if (persianDigits) JalaliCalendar.toPersianDigits(filter.activeFiltersCount.toString()) else filter.activeFiltersCount.toString())
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FilterAlt,
                                            contentDescription = "فیلترها",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.FilterAlt,
                                        contentDescription = "فیلترها",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isFilterPanelExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // ==========================================
                // EXPANDABLE PROFESSIONAL FILTER & SORT PANEL
                // ==========================================
                item {
                    AnimatedVisibility(
                        visible = isFilterPanelExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("professional_filter_card"),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Panel Header & Reset
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "فیلترها و مرتب‌سازی پیشرفته",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    if (filter.activeFiltersCount > 0) {
                                        OutlinedButton(
                                            onClick = onResetFilter,
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Icon(Icons.Default.FilterAltOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("پاکسازی فیلترها", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                // 1. Time Range Filter (بازه زمانی)
                                Text(
                                    text = "بازه زمانی:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TaskTimeRange.values().forEach { range ->
                                        val isSelected = filter.timeRange == range
                                        Surface(
                                            modifier = Modifier.clickable {
                                                onFilterChange(filter.category, filter.priority, filter.showCompletedOnly, filter.searchQuery, range, filter.sortOption)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                            border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)) else null
                                        ) {
                                            Text(
                                                text = range.label,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                // 2. Priority Filter (اولویت)
                                Text(
                                    text = "اولویت:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val priorityOptions = listOf(
                                        Pair("همه", null as TaskPriority?),
                                        Pair("فوری 🔴", TaskPriority.URGENT),
                                        Pair("بالا 🟠", TaskPriority.HIGH),
                                        Pair("متوسط 🟡", TaskPriority.MEDIUM),
                                        Pair("پایین 🟢", TaskPriority.LOW)
                                    )
                                    priorityOptions.forEach { (label, prioVal) ->
                                        val isSelected = filter.priority == prioVal
                                        Surface(
                                            modifier = Modifier.clickable {
                                                onFilterChange(filter.category, prioVal, filter.showCompletedOnly, filter.searchQuery, filter.timeRange, filter.sortOption)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                            border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)) else null
                                        ) {
                                            Text(
                                                text = label,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                // 3. Sorting Options (مرتب‌سازی)
                                Text(
                                    text = "مرتب‌سازی بر اساس:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TaskSortOption.values().forEach { sortOpt ->
                                        val isSelected = filter.sortOption == sortOpt
                                        Surface(
                                            modifier = Modifier.clickable {
                                                onFilterChange(filter.category, filter.priority, filter.showCompletedOnly, filter.searchQuery, filter.timeRange, sortOpt)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                                            border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)) else null
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(12.dp),
                                                    tint = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = sortOpt.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Status Filter Tabs (همه، در انتظار، انجام شده)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val statusOptions = listOf(
                            Triple("همه", null as Boolean?, filter.showCompletedOnly == null),
                            Triple("در انتظار", false as Boolean?, filter.showCompletedOnly == false),
                            Triple("انجام شده", true as Boolean?, filter.showCompletedOnly == true)
                        )

                        for ((label, statusVal, isSelected) in statusOptions) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onFilterChange(filter.category, filter.priority, statusVal, filter.searchQuery, filter.timeRange, filter.sortOption)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)) else null
                            ) {
                                Text(
                                    text = label,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Category Chips Row with Color-Coded Icons
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories) { cat ->
                            val isSelected = (cat == "همه" && filter.category == null) || (cat == filter.category)
                            val catConfig = TaskCategoryRegistry.getConfigForCategory(cat)
                            val catColor = catConfig.color

                            Surface(
                                modifier = Modifier.clickable {
                                    val newCat = if (cat == "همه") null else cat
                                    onFilterChange(newCat, filter.priority, filter.showCompletedOnly, filter.searchQuery, filter.timeRange, filter.sortOption)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    if (cat == "همه") MaterialTheme.colorScheme.primary else catColor
                                } else {
                                    if (cat == "همه") MaterialTheme.colorScheme.surfaceVariant else catColor.copy(alpha = 0.12f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) {
                                        if (cat == "همه") MaterialTheme.colorScheme.primary else catColor
                                    } else {
                                        if (cat == "همه") MaterialTheme.colorScheme.outline.copy(alpha = 0.2f) else catColor.copy(alpha = 0.35f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = catConfig.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = if (isSelected) Color.White else (if (cat == "همه") MaterialTheme.colorScheme.onSurfaceVariant else catColor)
                                    )
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) Color.White else (if (cat == "همه") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                                    )
                                }
                            }
                        }
                    }
                }

                // ==========================================
                // TASKS DISPLAY (1-COLUMN vs 2-COLUMN GRID)
                // ==========================================
                if (tasks.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "هیچ وظیفه‌ای برای نمایش یافت نشد",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (filter.activeFiltersCount > 0) "فیلترهای فعال را پاکسازی یا تغییر دهید." else "با زدن دکمه + وظیفه جدید خود را اضافه کنید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (displayMode == TaskViewDisplayMode.LIST_SINGLE) {
                    // Single Column View (Standard Cards with full details)
                    items(tasks, key = { it.id }) { task ->
                        SwipeableTaskItem(
                            task = task,
                            persianDigits = persianDigits,
                            onToggleComplete = { onToggleComplete(task) },
                            onEdit = { onEditTask(task) },
                            onDelete = { onDeleteTask(task) }
                        )
                    }
                } else {
                    // Two Column Grid View (Compact Cards with less details)
                    val pairs = tasks.chunked(2)
                    items(pairs, key = { it.first().id }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                CompactTaskItemCard(
                                    task = pair[0],
                                    persianDigits = persianDigits,
                                    onToggleComplete = { onToggleComplete(pair[0]) },
                                    onEdit = { onEditTask(pair[0]) },
                                    onDelete = { onDeleteTask(pair[0]) }
                                )
                            }
                            if (pair.size > 1) {
                                Box(modifier = Modifier.weight(1f)) {
                                    CompactTaskItemCard(
                                        task = pair[1],
                                        persianDigits = persianDigits,
                                        onToggleComplete = { onToggleComplete(pair[1]) },
                                        onEdit = { onEditTask(pair[1]) },
                                        onDelete = { onDeleteTask(pair[1]) }
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // ==========================================
            // MONTHLY CALENDAR VIEW MODE CONTENT
            // ==========================================
            if (displayMode == TaskViewDisplayMode.CALENDAR) {
                // Monthly Calendar Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_monthly_calendar_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Month / Year Navigation
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    if (calendarMonth == 1) {
                                        calendarMonth = 12
                                        calendarYear--
                                    } else {
                                        calendarMonth--
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ماه قبل")
                                }

                                val monthTitle = "${JalaliCalendar.MONTH_NAMES[calendarMonth - 1]} $calendarYear"
                                Text(
                                    text = if (persianDigits) JalaliCalendar.toPersianDigits(monthTitle) else monthTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )

                                IconButton(onClick = {
                                    if (calendarMonth == 12) {
                                        calendarMonth = 1
                                        calendarYear++
                                    } else {
                                        calendarMonth++
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "ماه بعد")
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Days of week header (شنبه تا جمعه)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                for (dayName in JalaliCalendar.SHORT_WEEKDAY_NAMES) {
                                    Text(
                                        text = dayName,
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (dayName == "ج") Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Calendar Grid (weeks)
                            val totalSlots = firstDayWeekdayIndex + daysInMonth
                            val rowsCount = (totalSlots + 6) / 7

                            for (row in 0 until rowsCount) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    for (col in 0 until 7) {
                                        val slotIndex = row * 7 + col
                                        val dayNumber = slotIndex - firstDayWeekdayIndex + 1

                                        if (dayNumber in 1..daysInMonth) {
                                            val isToday = (calendarYear == today.year && calendarMonth == today.month && dayNumber == today.day)
                                            val isSelected = (calendarYear == selectedCalendarDate.year && calendarMonth == selectedCalendarDate.month && dayNumber == selectedCalendarDate.day)
                                            val dateKey = "%04d/%02d/%02d".format(calendarYear, calendarMonth, dayNumber)
                                            val scheduledTasks = taskDatesMap[dateKey] ?: emptyList()
                                            val hasTasks = scheduledTasks.isNotEmpty()
                                            val allCompleted = hasTasks && scheduledTasks.all { it.isCompleted }

                                            val isFriday = col == 6
                                            val dayOccasions = remember(calendarMonth, dayNumber) {
                                                PersianOccasionsRepository.getOccasionsForDate(calendarMonth, dayNumber)
                                            }
                                            val isHoliday = isFriday || dayOccasions.any { it.isHoliday }

                                            val cellBorder = when {
                                                isSelected && isHoliday -> BorderStroke(2.dp, Color(0xFFFCA5A5))
                                                isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primaryContainer)
                                                isHoliday -> BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f))
                                                isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                                else -> null
                                            }

                                            val cellBackground = when {
                                                isSelected && isHoliday -> Color(0xFFDC2626)
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isHoliday -> Color(0xFFEF4444).copy(alpha = 0.18f)
                                                isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                else -> Color.Transparent
                                            }

                                            val textColor = when {
                                                isSelected -> Color.White
                                                isHoliday -> Color(0xFFDC2626)
                                                isToday -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .padding(2.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .then(
                                                        if (cellBorder != null) Modifier.border(cellBorder, RoundedCornerShape(10.dp)) else Modifier
                                                    )
                                                    .background(cellBackground)
                                                    .clickable {
                                                        selectedCalendarDate = JalaliDate(calendarYear, calendarMonth, dayNumber)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    val dayText = dayNumber.toString()
                                                    Text(
                                                        text = if (persianDigits) JalaliCalendar.toPersianDigits(dayText) else dayText,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isSelected || isToday || isHoliday) FontWeight.Bold else FontWeight.Normal
                                                        ),
                                                        color = textColor
                                                    )

                                                    // Task Indicator Dot
                                                    if (hasTasks) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .background(
                                                                    color = when {
                                                                        isSelected -> Color.White
                                                                        allCompleted -> Color(0xFF10B981) // Green
                                                                        isHoliday -> Color(0xFFDC2626)
                                                                        else -> MaterialTheme.colorScheme.primary
                                                                    },
                                                                    shape = CircleShape
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Jump to Today Button
                            OutlinedButton(
                                onClick = {
                                    calendarYear = today.year
                                    calendarMonth = today.month
                                    selectedCalendarDate = today
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("برو به امروز (${today.day} ${today.monthName})")
                            }
                        }
                    }
                }

                // Scheduled Tasks Header for Selected Day
                item {
                    val selectedDayName = JalaliCalendar.getDayOfWeekName(selectedCalendarDate)
                    val selectedDateDisplay = "$selectedDayName، ${selectedCalendarDate.day} ${selectedCalendarDate.monthName} ${selectedCalendarDate.year}"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "وظایف زمان‌بندی شده",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (persianDigits) JalaliCalendar.toPersianDigits(selectedDateDisplay) else selectedDateDisplay,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = if (persianDigits) "${JalaliCalendar.toPersianDigits(tasksForSelectedDate.size.toString())} کار" else "${tasksForSelectedDate.size} کار",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Scheduled Tasks List for Selected Day
                if (tasksForSelectedDate.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EventAvailable,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "هیچ وظیفه‌ای برای این روز زمان‌بندی نشده",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        onAddNewTaskForDate?.invoke(selectedCalendarDate) ?: onAddNewTask()
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("افزودن وظیفه برای این تاریخ")
                                }
                            }
                        }
                    }
                } else {
                    items(tasksForSelectedDate, key = { it.id }) { task ->
                        SwipeableTaskItem(
                            task = task,
                            persianDigits = persianDigits,
                            onToggleComplete = { onToggleComplete(task) },
                            onEdit = { onEditTask(task) },
                            onDelete = { onDeleteTask(task) }
                        )
                    }
                }
            }
        }

        // Scrim overlay when speed dial is active
        AnimatedVisibility(
            visible = isSpeedDialOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { isSpeedDialOpen = false }
                    .testTag("speed_dial_scrim")
            )
        }

        // Speed-Dial Floating Actions Container
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Speed Dial Options
            AnimatedVisibility(
                visible = isSpeedDialOpen,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom) + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom) + scaleOut(targetScale = 0.8f)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header label
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = "افزودن سریع با اولویت:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    // 1. Urgent (فوری)
                    QuickAddSpeedDialItem(
                        label = "کار فوری 🔴",
                        priorityColor = Color(0xFFEF4444),
                        icon = Icons.Default.Bolt,
                        testTag = "speed_dial_urgent",
                        onClick = {
                            isSpeedDialOpen = false
                            onAddNewTaskWithPriority?.invoke(TaskPriority.URGENT) ?: onAddNewTask()
                        }
                    )

                    // 2. High Priority (بالا)
                    QuickAddSpeedDialItem(
                        label = "اولویت بالا 🟠",
                        priorityColor = Color(0xFFF97316),
                        icon = Icons.Default.KeyboardDoubleArrowUp,
                        testTag = "speed_dial_high",
                        onClick = {
                            isSpeedDialOpen = false
                            onAddNewTaskWithPriority?.invoke(TaskPriority.HIGH) ?: onAddNewTask()
                        }
                    )

                    // 3. Medium Priority (متوسط)
                    QuickAddSpeedDialItem(
                        label = "اولویت متوسط 🟡",
                        priorityColor = Color(0xFFFBBF24),
                        icon = Icons.Default.HorizontalRule,
                        testTag = "speed_dial_medium",
                        onClick = {
                            isSpeedDialOpen = false
                            onAddNewTaskWithPriority?.invoke(TaskPriority.MEDIUM) ?: onAddNewTask()
                        }
                    )

                    // 4. Low Priority (پایین)
                    QuickAddSpeedDialItem(
                        label = "اولویت پایین 🟢",
                        priorityColor = Color(0xFF10B981),
                        icon = Icons.Default.KeyboardArrowDown,
                        testTag = "speed_dial_low",
                        onClick = {
                            isSpeedDialOpen = false
                            onAddNewTaskWithPriority?.invoke(TaskPriority.LOW) ?: onAddNewTask()
                        }
                    )

                    // 5. Standard / Normal Add (عادی)
                    QuickAddSpeedDialItem(
                        label = "ثبت کامل وظیفه 📝",
                        priorityColor = MaterialTheme.colorScheme.primary,
                        icon = Icons.Default.Add,
                        testTag = "speed_dial_standard",
                        onClick = {
                            isSpeedDialOpen = false
                            if (displayMode == TaskViewDisplayMode.CALENDAR) {
                                onAddNewTaskForDate?.invoke(selectedCalendarDate) ?: onAddNewTask()
                            } else {
                                onAddNewTask()
                            }
                        }
                    )
                }
            }

            // Main Speed-Dial Trigger FAB
            val fabRotation by animateFloatAsState(
                targetValue = if (isSpeedDialOpen) 45f else 0f,
                label = "fab_rotation"
            )

            FloatingActionButton(
                onClick = {
                    isSpeedDialOpen = !isSpeedDialOpen
                },
                modifier = Modifier
                    .testTag("add_task_fab")
                    .testTag("quick_add_speed_dial_fab"),
                containerColor = if (isSpeedDialOpen) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primary,
                contentColor = if (isSpeedDialOpen) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (isSpeedDialOpen) "بستن منوی افزودن سریع" else "افزودن سریع وظیفه (Speed Dial)",
                    modifier = Modifier.rotate(fabRotation)
                )
            }
        }
    }
}

@Composable
private fun QuickAddSpeedDialItem(
    label: String,
    priorityColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            shadowElevation = 3.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = priorityColor,
            contentColor = Color.White,
            shape = CircleShape
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
