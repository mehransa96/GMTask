package com.example.ui.components

import com.example.calendar.PersianText
import com.example.calendar.MonthLayout
import com.example.ui.theme.AppTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
fun PersianDatePickerDialog(
    initialDate: JalaliDate = JalaliCalendar.now(),
    onDateSelected: (JalaliDate) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedYear by remember { mutableIntStateOf(initialDate.year) }
    var selectedMonth by remember { mutableIntStateOf(initialDate.month) }
    var selectedDay by remember { mutableIntStateOf(initialDate.day) }

    val daysInMonth = JalaliCalendar.getDaysInMonth(selectedYear, selectedMonth)
    val startDayOfWeek = JalaliCalendar.getDayOfWeek(selectedYear, selectedMonth, 1)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.persian_date_picker_dialog_01),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Header with Month/Year Navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (selectedMonth == 1) {
                                selectedMonth = 12
                                selectedYear -= 1
                            } else {
                                selectedMonth -= 1
                            }
                            val max = JalaliCalendar.getDaysInMonth(selectedYear, selectedMonth)
                            if (selectedDay > max) selectedDay = max
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.persian_date_picker_dialog_04))
                    }

                    Text(
                        text = "${JalaliDate(selectedYear, selectedMonth, 1).getMonthName()} $selectedYear",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(
                        onClick = {
                            if (selectedMonth == 12) {
                                selectedMonth = 1
                                selectedYear += 1
                            } else {
                                selectedMonth += 1
                            }
                            val max = JalaliCalendar.getDaysInMonth(selectedYear, selectedMonth)
                            if (selectedDay > max) selectedDay = max
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.persian_date_picker_dialog_05))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Week day headers (Saturday to Friday)
                val weekDays = listOf(
                    "ش" to false,
                    "ی" to false,
                    "د" to false,
                    "س" to false,
                    "چ" to false,
                    "پ" to false,
                    "ج" to true
                )
                val holidayColor = AppTheme.status.holiday

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    weekDays.forEach { (dayName, isWeekend) ->
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isWeekend) holidayColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(36.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Days Grid: plain week rows sized by their content. The old 220dp scrolling
                // grid cut off the sixth week of months that span six weeks.
                val today = JalaliCalendar.now()
                Column(modifier = Modifier.fillMaxWidth()) {
                    MonthLayout.weeks(selectedYear, selectedMonth).forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            week.forEach { day ->
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    if (day == null) {
                                        Spacer(modifier = Modifier.size(40.dp))
                                    } else {
                                        val dayNum: Int = day
                                        val isSelected = (dayNum == selectedDay)
                                        val isToday = selectedYear == today.year && selectedMonth == today.month && dayNum == today.day
                                        val holidayInfo = com.example.calendar.PersianHolidays.getHoliday(selectedYear, selectedMonth, dayNum)
                                        val isFriday = com.example.calendar.PersianHolidays.isFriday(selectedYear, selectedMonth, dayNum)
                                        val isHoliday = (holidayInfo != null || isFriday)
                                        Box(
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isSelected -> MaterialTheme.colorScheme.primary
                                                        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                                        holidayInfo != null -> holidayColor.copy(alpha = 0.12f)
                                                        isFriday -> holidayColor.copy(alpha = 0.06f)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .clickable {
                                                    selectedDay = dayNum
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = PersianText.toPersianDigits(dayNum.toString()),
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected || isToday || isHoliday) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    holidayInfo != null || isFriday -> holidayColor
                                                    isToday -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val currentSelectedHoliday = com.example.calendar.PersianHolidays.getHoliday(selectedYear, selectedMonth, selectedDay)
                val isSelectedDayFriday = com.example.calendar.PersianHolidays.isFriday(selectedYear, selectedMonth, selectedDay)
                if (currentSelectedHoliday != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.persian_date_picker_dialog_06, currentSelectedHoliday.title),
                        style = MaterialTheme.typography.bodySmall,
                        color = holidayColor,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (isSelectedDayFriday) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.persian_date_picker_dialog_02),
                        style = MaterialTheme.typography.bodySmall,
                        color = holidayColor,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.add_task_bottom_sheet_18))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onDateSelected(JalaliDate(selectedYear, selectedMonth, selectedDay))
                        }
                    ) {
                        Text(stringResource(R.string.persian_date_picker_dialog_03))
                    }
                }
            }
        }
    }
}
