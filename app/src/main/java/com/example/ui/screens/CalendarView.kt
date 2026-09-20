package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.ui.components.TaskItemCard

@Composable
fun CalendarView(
    tasks: List<TaskEntity>,
    selectedDate: JalaliDate,
    persianDigits: Boolean,
    onSelectDate: (JalaliDate) -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onAddNewTaskForDate: (JalaliDate) -> Unit
) {
    var viewYear by remember { mutableStateOf(selectedDate.year) }
    var viewMonth by remember { mutableStateOf(selectedDate.month) }

    val today = remember { JalaliCalendar.now() }

    // Number of days in this Jalali month
    val daysInMonth = remember(viewYear, viewMonth) {
        JalaliCalendar.getDaysInJalaliMonth(viewYear, viewMonth)
    }

    // First day of month weekday (0 = شنبه, ..., 6 = جمعه)
    val firstDayWeekdayIndex = remember(viewYear, viewMonth) {
        JalaliCalendar.getDayOfWeekIndex(JalaliDate(viewYear, viewMonth, 1))
    }

    // Dates that have tasks in this month
    val taskDatesMap = remember(tasks, viewYear, viewMonth) {
        val monthPrefix = "%04d/%02d/".format(viewYear, viewMonth)
        tasks.filter { it.dueDateJalali.startsWith(monthPrefix) }
            .groupBy { it.dueDateJalali }
    }

    // Tasks for selected date
    val selectedDateFormatted = remember(selectedDate) {
        "%04d/%02d/%02d".format(selectedDate.year, selectedDate.month, selectedDate.day)
    }
    val tasksForSelectedDate = remember(tasks, selectedDateFormatted) {
        tasks.filter { it.dueDateJalali == selectedDateFormatted }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))

            // Calendar Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Month navigation header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Prev month button
                        IconButton(onClick = {
                            if (viewMonth == 1) {
                                viewMonth = 12
                                viewYear--
                            } else {
                                viewMonth--
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ماه قبل")
                        }

                        // Month & Year title
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val monthTitle = "${JalaliCalendar.MONTH_NAMES[viewMonth - 1]} ${viewYear}"
                            Text(
                                text = if (persianDigits) JalaliCalendar.toPersianDigits(monthTitle) else monthTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Next month button
                        IconButton(onClick = {
                            if (viewMonth == 12) {
                                viewMonth = 1
                                viewYear++
                            } else {
                                viewMonth++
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
                                    val isToday = (viewYear == today.year && viewMonth == today.month && dayNumber == today.day)
                                    val isSelected = (viewYear == selectedDate.year && viewMonth == selectedDate.month && dayNumber == selectedDate.day)
                                    val dateKey = "%04d/%02d/%02d".format(viewYear, viewMonth, dayNumber)
                                    val hasTasks = taskDatesMap.containsKey(dateKey)

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .background(
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                onSelectDate(JalaliDate(viewYear, viewMonth, dayNumber))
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
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    col == 6 -> Color(0xFFEF4444) // جمعه
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )

                                            // Task Dot Indicator
                                            if (hasTasks) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                                            CircleShape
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

                    // Quick "Today" button
                    OutlinedButton(
                        onClick = {
                            viewYear = today.year
                            viewMonth = today.month
                            onSelectDate(today)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("رفتن به امروز")
                    }
                }
            }
        }

        // Section header for selected date tasks
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    val dateHeader = "${JalaliCalendar.getDayOfWeekName(selectedDate)}، ${selectedDate.day} ${selectedDate.monthName}"
                    Text(
                        text = "وظایف $dateHeader",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val countStr = "${tasksForSelectedDate.size} وظیفه"
                    Text(
                        text = if (persianDigits) JalaliCalendar.toPersianDigits(countStr) else countStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Button(
                    onClick = { onAddNewTaskForDate(selectedDate) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("وظیفه جدید")
                }
            }
        }

        if (tasksForSelectedDate.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "برای این تاریخ هنوز هیچ کاری ثبت نشده است.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(tasksForSelectedDate, key = { it.id }) { task ->
                TaskItemCard(
                    task = task,
                    persianDigits = persianDigits,
                    onToggleComplete = { onToggleComplete(task) },
                    onEdit = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}
