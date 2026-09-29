package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.data.TaskEntity
import com.example.ui.CalendarViewModel
import com.example.ui.TaskViewModel
import com.example.ui.components.CreatorTagBadge
import com.example.ui.components.EmptyTasksState
import com.example.ui.components.TaskItemCard
import com.example.ui.components.VoiceToTaskDialog
import com.example.ui.theme.*
import com.example.ui.util.*

@Composable
fun CalendarView(
    viewModel: TaskViewModel,
    calendarViewModel: CalendarViewModel,
    onEditTask: (TaskEntity) -> Unit,
    onAddNewTaskWithDate: (JalaliDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedDate by calendarViewModel.selectedDate.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val selectedDateTasks by calendarViewModel.selectedDateTasks.collectAsState()
    val dailyNote by calendarViewModel.selectedDateNote.collectAsState()

    var noteText by remember(dailyNote) { mutableStateOf(dailyNote?.content ?: "") }
    var isEditingNote by remember { mutableStateOf(false) }
    var showVoiceDialogForDate by remember { mutableStateOf(false) }
    var recurringTaskToDelete by remember { mutableStateOf<TaskEntity?>(null) }

    var currentYear by remember { mutableIntStateOf(selectedDate.year) }
    var currentMonth by remember { mutableIntStateOf(selectedDate.month) }

    val today = remember { JalaliCalendar.now() }
    val daysInMonth = remember(currentYear, currentMonth) { JalaliCalendar.getDaysInMonth(currentYear, currentMonth) }
    val startDayOfWeek = remember(currentYear, currentMonth) { JalaliCalendar.getDayOfWeek(currentYear, currentMonth, 1) }
    val monthHolidays = remember(currentYear, currentMonth) {
        PersianHolidays.getMonthHolidays(currentYear, currentMonth)
    }
    val taskDates = remember(allTasks) { allTasks.map { it.dueDateJalali }.toSet() }

    // Holiday red accent color
    val holidayColor = Color(0xFFE53935)
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Top Brand Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "GM",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Text(
                    text = "GMTask تقویم",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            CreatorTagBadge()
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Month Selector Header Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (currentMonth == 1) {
                            currentMonth = 12
                            currentYear -= 1
                        } else {
                            currentMonth -= 1
                        }
                    },
                    modifier = Modifier
                        .pressScaleEffect(0.92f)
                        .testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "ماه قبل",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${JalaliDate(currentYear, currentMonth, 1).getMonthName()} $currentYear",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (monthHolidays.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = holidayColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.8.dp, holidayColor.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = "${monthHolidays.size} تعطیلی",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = holidayColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Quick Return to Today pill if browsing another month/year
                    if (currentYear != today.year || currentMonth != today.month) {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentYear = today.year
                                currentMonth = today.month
                                calendarViewModel.setSelectedDate(today)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .height(28.dp)
                                .pressScaleEffect(0.94f)
                        ) {
                            Text("امروز", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (currentMonth == 12) {
                            currentMonth = 1
                            currentYear += 1
                        } else {
                            currentMonth += 1
                        }
                    },
                    modifier = Modifier
                        .pressScaleEffect(0.92f)
                        .testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "ماه بعد",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Weekday Headers (RTL: Shambeh -> Jomeh)
        val weekDays = listOf(
            "ش" to false,
            "ی" to false,
            "د" to false,
            "س" to false,
            "چ" to false,
            "پ" to false,
            "ج" to true // Friday is weekend holiday in Iran
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                weekDays.forEach { (d, isWeekend) ->
                    Text(
                        text = d,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isWeekend) holidayColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(36.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Month Grid with Smooth Animated Switching
        AnimatedContent(
            targetState = currentYear to currentMonth,
            transitionSpec = {
                val (targetY, targetM) = targetState
                val (initY, initM) = initialState
                val targetValue = targetY * 12 + targetM
                val initValue = initY * 12 + initM
                val forward = targetValue >= initValue

                (slideInHorizontally(
                    initialOffsetX = { fullWidth -> if (forward) fullWidth / 2 else -fullWidth / 2 },
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(animationSpec = tween(220))).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> if (forward) -fullWidth / 2 else fullWidth / 2 },
                        animationSpec = tween(180)
                    ) + fadeOut(animationSpec = tween(180))
                )
            },
            label = "calendarMonthGridAnimatedContent",
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
        ) { (gridYear, gridMonth) ->
            val monthDays = JalaliCalendar.getDaysInMonth(gridYear, gridMonth)
            val monthStartDay = JalaliCalendar.getDayOfWeek(gridYear, gridMonth, 1)
            val cellsCount = monthStartDay + monthDays

            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.fillMaxSize()
            ) {
                items(cellsCount) { idx ->
                    if (idx < monthStartDay) {
                        Spacer(modifier = Modifier.size(38.dp))
                    } else {
                        val dayNum = idx - monthStartDay + 1
                        val dateObj = JalaliDate(gridYear, gridMonth, dayNum)
                        val dateStr = dateObj.formatNumeric(false)

                        val isSelected = (selectedDate.year == gridYear && selectedDate.month == gridMonth && selectedDate.day == dayNum)
                        val isToday = (today.year == gridYear && today.month == gridMonth && today.day == dayNum)
                        val holidayInfo = PersianHolidays.getHoliday(gridYear, gridMonth, dayNum)
                        val isFriday = PersianHolidays.isFriday(gridYear, gridMonth, dayNum)
                        val isHoliday = (holidayInfo != null || isFriday)
                        val hasTasks = dateStr in taskDates

                        val cellScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.08f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "calDayScale_$dayNum"
                        )

                        val cellBgColor by animateColorAsState(
                            targetValue = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                holidayInfo != null -> holidayColor.copy(alpha = 0.12f)
                                isFriday -> holidayColor.copy(alpha = 0.06f)
                                else -> Color.Transparent
                            },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                            label = "calDayBgColor_$dayNum"
                        )

                        Box(
                            modifier = Modifier
                                .padding(2.dp)
                                .height(38.dp)
                                .graphicsLayer {
                                    scaleX = cellScale
                                    scaleY = cellScale
                                }
                                .clip(RoundedCornerShape(10.dp))
                                .background(cellBgColor)
                                .then(
                                    if (isToday && !isSelected) {
                                        Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                            RoundedCornerShape(10.dp)
                                        )
                                    } else if (holidayInfo != null && !isSelected) {
                                        Modifier.border(
                                            1.dp,
                                            holidayColor.copy(alpha = 0.35f),
                                            RoundedCornerShape(10.dp)
                                        )
                                    } else Modifier
                                )
                                .pressScaleEffect(pressedScale = 0.92f)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    calendarViewModel.setSelectedDate(dateObj)
                                }
                                .testTag("calendar_day_$dayNum"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                // English numeral cleanly displayed
                                Text(
                                    text = "$dayNum",
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isToday || isHoliday) FontWeight.Bold else FontWeight.SemiBold,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        holidayInfo != null || isFriday -> holidayColor
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )

                                // Status dots: Red for holiday, Primary/OnPrimary for tasks
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.height(5.dp)
                                ) {
                                    if (holidayInfo != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else holidayColor)
                                        )
                                    }
                                    if (hasTasks) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Official Holidays of this Month Section
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Celebration,
                            contentDescription = null,
                            tint = holidayColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تعطیلات رسمی ${JalaliDate(currentYear, currentMonth, 1).getMonthName()}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (monthHolidays.isNotEmpty()) "${monthHolidays.size} مناسبت" else "بدون تعطیلی",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (monthHolidays.isNotEmpty()) holidayColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (monthHolidays.isEmpty()) {
                    Text(
                        text = "در این ماه به جز روزهای جمعه، تعطیل رسمی دیگری در تقویم کشور ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(monthHolidays) { h ->
                            val isChipSelected = (selectedDate.year == currentYear &&
                                    selectedDate.month == currentMonth &&
                                    selectedDate.day == h.day)

                            val chipBgColor by animateColorAsState(
                                targetValue = if (isChipSelected) holidayColor else holidayColor.copy(alpha = 0.08f),
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                                label = "holidayChipBg"
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = chipBgColor,
                                border = BorderStroke(
                                    1.dp,
                                    if (isChipSelected) holidayColor else holidayColor.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .pressScaleEffect(pressedScale = 0.94f)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        calendarViewModel.setSelectedDate(JalaliDate(currentYear, currentMonth, h.day))
                                    }
                                    .testTag("holiday_chip_${h.day}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${h.day}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isChipSelected) Color.White else holidayColor
                                    )
                                    Text(
                                        text = "•",
                                        fontSize = 11.sp,
                                        color = if (isChipSelected) Color.White.copy(alpha = 0.7f) else holidayColor.copy(alpha = 0.5f)
                                    )
                                    Text(
                                        text = h.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isChipSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Selected Date Section Header & Actions
        val selectedHoliday = PersianHolidays.getHoliday(selectedDate.year, selectedDate.month, selectedDate.day)
        val isSelectedDateFriday = PersianHolidays.isFriday(selectedDate.year, selectedDate.month, selectedDate.day)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${selectedDate.getDayOfWeekName()}، ${selectedDate.day} ${selectedDate.getMonthName()} ${selectedDate.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedHoliday != null || isSelectedDateFriday) holidayColor else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${selectedDateTasks.size} وظیفه برای این روز",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Voice Add Task for this date
                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showVoiceDialogForDate = true
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .pressScaleEffect(0.92f)
                        .testTag("btn_calendar_voice_add")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "ثبت صوتی وظیفه برای این تاریخ",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Daily Note Button
                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isEditingNote = !isEditingNote
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .pressScaleEffect(0.92f)
                ) {
                    Icon(
                        imageVector = if (dailyNote?.content?.isNotBlank() == true) Icons.Default.EditNote else Icons.Default.NoteAdd,
                        contentDescription = "یادداشت روزانه",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Add Task for this date
                FilledIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddNewTaskWithDate(selectedDate)
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .pressScaleEffect(0.92f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "افزودن وظیفه",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Official Holiday / Weekend Announcement Card
        if (selectedHoliday != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = holidayColor.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, holidayColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(holidayColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Celebration,
                            contentDescription = null,
                            tint = holidayColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "تعطیل رسمی",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = holidayColor
                        )
                        Text(
                            text = selectedHoliday.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else if (isSelectedDateFriday) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(holidayColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Weekend,
                            contentDescription = null,
                            tint = holidayColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "تعطیلی هفتگی (جمعه)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = holidayColor
                    )
                }
            }
        }

        // Daily Note Expansion
        AnimatedVisibility(
            visible = isEditingNote,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    calendarViewModel.saveDailyNote(selectedDate.formatNumeric(false), noteText)
                                    isEditingNote = false
                                },
                                modifier = Modifier.pressScaleEffect(0.95f)
                            ) {
                                Text("ذخیره یادداشت")
                            }
                        }
                    }
                }
            }
        }

        if (!isEditingNote && dailyNote?.content?.isNotBlank() == true) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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

        // Selected Date Tasks List with Silky Crossfade and Physics Slide
        AnimatedContent(
            targetState = selectedDateTasks.isEmpty() to selectedDate.formatNumeric(false),
            transitionSpec = {
                (fadeIn(animationSpec = tween(200, easing = MotionPhysics.EmphasizedDecelerate)) +
                 slideInVertically(
                     initialOffsetY = { 24 },
                     animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f)
                 )).togetherWith(
                    fadeOut(animationSpec = tween(120, easing = MotionPhysics.EmphasizedAccelerate))
                )
            },
            label = "calendarTasksAnimatedContent",
            modifier = Modifier.fillMaxSize()
        ) { (isEmpty, _) ->
            if (isEmpty) {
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
                            onDelete = {
                                if (task.recurrence != com.example.data.TaskRecurrence.NONE) {
                                    recurringTaskToDelete = task
                                } else {
                                    viewModel.deleteTask(task)
                                }
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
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
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "وظیفه «${target.title}» دارای تکرار خودکار است.\nمایلید فقط همین نوبت حذف شود یا تمام وظایف این سری تکرار؟",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTaskWithSeriesOption(target, deleteEntireSeries = true)
                        recurringTaskToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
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
                            viewModel.deleteTask(target)
                            recurringTaskToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Text("فقط این نوبت", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        )
    }

    if (showVoiceDialogForDate) {
        VoiceToTaskDialog(
            isOpen = showVoiceDialogForDate,
            initialDate = selectedDate,
            onDismiss = { showVoiceDialogForDate = false },
            onSaveTask = { task ->
                viewModel.saveTask(task)
                showVoiceDialogForDate = false
            }
        )
    }
}
