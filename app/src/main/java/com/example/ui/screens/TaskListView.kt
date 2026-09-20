package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    onAddNewTaskForDate: ((JalaliDate) -> Unit)? = null
) {
    val today = remember { JalaliCalendar.now() }
    val todayPersian = remember {
        val str = "${JalaliCalendar.getDayOfWeekName(today)}، ${today.day} ${today.monthName} ${today.year}"
        if (persianDigits) JalaliCalendar.toPersianDigits(str) else str
    }

    var displayMode by remember { mutableStateOf(TaskViewDisplayMode.LIST_SINGLE) }
    var isFilterPanelExpanded by remember { mutableStateOf(false) }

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

    val categories = listOf("همه", "کاری", "شخصی", "تحصیلی", "خرید", "سلامت", "عمومی")

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header with Persian Date & Status
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "برنامه و وظایف",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = todayPersian,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            val compText = "$completedCount/$totalCount"
                            Text(
                                text = if (persianDigits) JalaliCalendar.toPersianDigits(compText) else compText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 2. View Mode Toggle (۱ ستونه / ۲ ستونه فشرده / تقویم ماهانه)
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // 1. Single Column List
                        val isListSingle = displayMode == TaskViewDisplayMode.LIST_SINGLE
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { displayMode = TaskViewDisplayMode.LIST_SINGLE }
                                .testTag("view_toggle_list_single"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isListSingle) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shadowElevation = if (isListSingle) 2.dp else 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatListBulleted,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isListSingle) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "۱ ستونه",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isListSingle) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isListSingle) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // 2. Two Column Grid (فشرده)
                        val isGridTwo = displayMode == TaskViewDisplayMode.GRID_TWO_COLUMN
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { displayMode = TaskViewDisplayMode.GRID_TWO_COLUMN }
                                .testTag("view_toggle_grid_two"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isGridTwo) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shadowElevation = if (isGridTwo) 2.dp else 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GridView,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isGridTwo) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "۲ ستونه",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isGridTwo) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isGridTwo) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // 3. Monthly Calendar View
                        val isCalendar = displayMode == TaskViewDisplayMode.CALENDAR
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { displayMode = TaskViewDisplayMode.CALENDAR }
                                .testTag("view_toggle_calendar"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCalendar) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shadowElevation = if (isCalendar) 2.dp else 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isCalendar) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "تقویم",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isCalendar) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isCalendar) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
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

                // Search Bar + Professional Filter Trigger Button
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

                // Category Chips Row
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(categories) { cat ->
                            val isSelected = (cat == "همه" && filter.category == null) || (cat == filter.category)
                            Surface(
                                modifier = Modifier.clickable {
                                    val newCat = if (cat == "همه") null else cat
                                    onFilterChange(newCat, filter.priority, filter.showCompletedOnly, filter.searchQuery, filter.timeRange, filter.sortOption)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)) else null
                            ) {
                                Text(
                                    text = cat,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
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

        // Floating Action Button to Add New Task
        FloatingActionButton(
            onClick = {
                if (displayMode == TaskViewDisplayMode.CALENDAR) {
                    onAddNewTaskForDate?.invoke(selectedCalendarDate) ?: onAddNewTask()
                } else {
                    onAddNewTask()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("add_task_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Default.Add, contentDescription = "افزودن وظیفه جدید")
        }
    }
}
