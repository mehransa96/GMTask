package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.data.TaskEntity
import com.example.ui.TaskViewModel
import com.example.ui.components.EmptyTasksState
import com.example.ui.components.TaskItemCard

@Composable
fun CalendarView(
    viewModel: TaskViewModel,
    onEditTask: (TaskEntity) -> Unit,
    onAddNewTaskWithDate: (JalaliDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedDate by viewModel.selectedDate.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val selectedDateTasks by viewModel.selectedDateTasks.collectAsState()
    val dailyNote by viewModel.selectedDateNote.collectAsState()

    var noteText by remember(dailyNote) { mutableStateOf(dailyNote?.content ?: "") }
    var isEditingNote by remember { mutableStateOf(false) }

    var currentYear by remember { mutableIntStateOf(selectedDate.year) }
    var currentMonth by remember { mutableIntStateOf(selectedDate.month) }

    val daysInMonth = JalaliCalendar.getDaysInMonth(currentYear, currentMonth)
    val startDayOfWeek = JalaliCalendar.getDayOfWeek(currentYear, currentMonth, 1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Month Selector Header
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (currentMonth == 1) {
                        currentMonth = 12
                        currentYear -= 1
                    } else {
                        currentMonth -= 1
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "ماه قبل")
                }

                Text(
                    text = "${JalaliDate(currentYear, currentMonth, 1).getMonthName()} $currentYear",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                IconButton(onClick = {
                    if (currentMonth == 12) {
                        currentMonth = 1
                        currentYear += 1
                    } else {
                        currentMonth += 1
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ماه بعد")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Day Headers (RTL: Shambeh -> Jomeh)
        val weekDays = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            weekDays.forEach { d ->
                Text(
                    text = d,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Month Grid
        val totalCells = startDayOfWeek + daysInMonth
        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
        ) {
            items(totalCells) { idx ->
                if (idx < startDayOfWeek) {
                    Spacer(modifier = Modifier.size(36.dp))
                } else {
                    val dayNum = idx - startDayOfWeek + 1
                    val dateObj = JalaliDate(currentYear, currentMonth, dayNum)
                    val dateStr = dateObj.formatNumeric(false)
                    val isSelected = (selectedDate.year == currentYear && selectedDate.month == currentMonth && selectedDate.day == dayNum)
                    val isToday = (JalaliCalendar.now().year == currentYear && JalaliCalendar.now().month == currentMonth && JalaliCalendar.now().day == dayNum)
                    val hasTasks = allTasks.any { it.dueDateJalali == dateStr }

                    Box(
                        modifier = Modifier
                            .padding(2.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable {
                                viewModel.setSelectedDate(dateObj)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$dayNum",
                                fontSize = 12.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (hasTasks) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Selected Date Section with Tasks & Daily Note
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${selectedDate.day} ${selectedDate.getMonthName()} ${selectedDate.year}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { isEditingNote = !isEditingNote },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NoteAdd,
                        contentDescription = "یادداشت روزانه",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }

                IconButton(
                    onClick = { onAddNewTaskWithDate(selectedDate) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "افزودن وظیفه",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Daily Note Box if opened
        if (isEditingNote) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        placeholder = { Text("یادداشت روزانه برای این تاریخ...") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { isEditingNote = false }) {
                            Text("بستن")
                        }
                        Button(onClick = {
                            viewModel.saveDailyNote(selectedDate.formatNumeric(false), noteText)
                            isEditingNote = false
                        }) {
                            Text("ذخیره یادداشت")
                        }
                    }
                }
            }
        } else if (dailyNote?.content?.isNotBlank() == true) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isEditingNote = true }
            ) {
                Text(
                    text = "📝 یادداشت: ${dailyNote?.content}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Selected Date Tasks List
        if (selectedDateTasks.isEmpty()) {
            EmptyTasksState(
                title = "برای این تاریخ وظیفه‌ای ثبت نشده است",
                subtitle = "روی دکمه + کلیک کنید تا وظیفه جدید برای این روز اضافه کنید"
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(selectedDateTasks, key = { it.id }) { task ->
                    TaskItemCard(
                        task = task,
                        onToggleCompleted = { viewModel.toggleTaskCompletion(task, it) },
                        onClick = { onEditTask(task) },
                        onDelete = { viewModel.deleteTask(task) }
                    )
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }
}
