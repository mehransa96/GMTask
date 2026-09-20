package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import com.example.ui.theme.TaskCategoryRegistry
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.GeminiAiAssistant
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditDialog(
    initialTask: TaskEntity? = null,
    defaultJalaliDate: JalaliDate? = null,
    defaultPriority: TaskPriority? = null,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        title: String,
        description: String,
        category: String,
        priority: TaskPriority,
        dueDateJalali: String,
        dueTime: String,
        hasAlarm: Boolean
    ) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val today = remember { JalaliCalendar.now() }

    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    var description by remember { mutableStateOf(initialTask?.description.orEmpty()) }
    var category by remember { mutableStateOf(initialTask?.category ?: "کاری") }
    var priority by remember { mutableStateOf(initialTask?.priority ?: defaultPriority ?: TaskPriority.MEDIUM) }

    // Parse or default Jalali Date
    val initialDate = remember {
        if (!initialTask?.dueDateJalali.isNullOrBlank()) {
            val parts = initialTask!!.dueDateJalali.split("/").mapNotNull { it.trim().toIntOrNull() }
            if (parts.size == 3) JalaliDate(parts[0], parts[1], parts[2]) else (defaultJalaliDate ?: today)
        } else {
            defaultJalaliDate ?: today
        }
    }

    var selectedYear by remember { mutableStateOf(initialDate.year) }
    var selectedMonth by remember { mutableStateOf(initialDate.month) }
    var selectedDay by remember { mutableStateOf(initialDate.day) }

    var dueHour by remember {
        val timeParts = initialTask?.dueTime?.split(":")?.mapNotNull { it.trim().toIntOrNull() }
        mutableStateOf(if (timeParts?.size == 2) timeParts[0] else 10)
    }
    var dueMinute by remember {
        val timeParts = initialTask?.dueTime?.split(":")?.mapNotNull { it.trim().toIntOrNull() }
        mutableStateOf(if (timeParts?.size == 2) timeParts[1] else 0)
    }

    var hasAlarm by remember { mutableStateOf(initialTask?.hasAlarm ?: true) }
    var isBreakingDown by remember { mutableStateOf(false) }

    val availableCategories = remember {
        TaskCategoryRegistry.DEFAULT_CATEGORIES.map { it.name }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTask == null) "تعریف وظیفه جدید" else "ویرایش وظیفه",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان کار") },
                    placeholder = { Text("مثال: تکمیل گزارش مالی ماهانه") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                // Description + AI breakdown button
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات و یادداشت‌ها") },
                    placeholder = { Text("جزئیات، نکات کلیدی...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .testTag("task_desc_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                // AI task breakdown assistant
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            coroutineScope.launch {
                                isBreakingDown = true
                                val steps = GeminiAiAssistant.breakdownTask(title)
                                val addedSteps = "\n📌 گام‌های پیشنهادی هوش مصنوعی:\n" + steps.joinToString("\n") { "• $it" }
                                description = (description + addedSteps).trim()
                                isBreakingDown = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_breakdown_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    enabled = !isBreakingDown && title.isNotBlank()
                ) {
                    if (isBreakingDown) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("در حال تولید گام‌ها با هوش مصنوعی...")
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تقسیم هوشمند کار به زیروظایف")
                    }
                }

                // Priority selector
                Text("اولویت:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (p in TaskPriority.values()) {
                        val isSelected = priority == p
                        val pColor = when (p) {
                            TaskPriority.URGENT -> Color(0xFFEF4444)
                            TaskPriority.HIGH -> Color(0xFFF97316)
                            TaskPriority.MEDIUM -> Color(0xFFFBBF24)
                            TaskPriority.LOW -> Color(0xFF10B981)
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { priority = p },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) pColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, pColor) else null
                        ) {
                            Text(
                                text = p.label,
                                modifier = Modifier.padding(vertical = 8.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) pColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Category selector with Color-Coded Icon
                Text("دسته‌بندی و نشان رنگی:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (cat in availableCategories) {
                        val isSelected = category == cat
                        val catConfig = TaskCategoryRegistry.getConfigForCategory(cat)
                        val catColor = catConfig.color

                        Surface(
                            modifier = Modifier.clickable { category = cat },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) catColor else catColor.copy(alpha = 0.12f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (isSelected) catColor else catColor.copy(alpha = 0.4f)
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
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isSelected) Color.White else catColor
                                )
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Persian Date Picker
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تاریخ شمسی:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }

                // Quick Date selector chips (امروز، فردا، هفته بعد)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedYear = today.year
                                selectedMonth = today.month
                                selectedDay = today.day
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "امروز",
                            modifier = Modifier.padding(vertical = 6.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val tomorrowMillis = System.currentTimeMillis() + 86400000L
                                val tDate = JalaliCalendar.fromEpochMillis(tomorrowMillis)
                                selectedYear = tDate.year
                                selectedMonth = tDate.month
                                selectedDay = tDate.day
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "فردا",
                            modifier = Modifier.padding(vertical = 6.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val nextWeekMillis = System.currentTimeMillis() + 7 * 86400000L
                                val nwDate = JalaliCalendar.fromEpochMillis(nextWeekMillis)
                                selectedYear = nwDate.year
                                selectedMonth = nwDate.month
                                selectedDay = nwDate.day
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "هفته آینده",
                            modifier = Modifier.padding(vertical = 6.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                // Date selectors (Day, Month, Year)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Day (1..31)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("روز", style = MaterialTheme.typography.labelSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    val maxDays = JalaliCalendar.getDaysInJalaliMonth(selectedYear, selectedMonth)
                                    selectedDay = if (selectedDay < maxDays) selectedDay + 1 else 1
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(selectedDay.toString())
                            }
                        }
                    }

                    // Month (1..12)
                    Column(modifier = Modifier.weight(1.5f)) {
                        Text("ماه", style = MaterialTheme.typography.labelSmall)
                        OutlinedButton(
                            onClick = {
                                selectedMonth = if (selectedMonth < 12) selectedMonth + 1 else 1
                                val maxDays = JalaliCalendar.getDaysInJalaliMonth(selectedYear, selectedMonth)
                                if (selectedDay > maxDays) selectedDay = maxDays
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(JalaliCalendar.MONTH_NAMES[selectedMonth - 1], maxLines = 1)
                        }
                    }

                    // Year
                    Column(modifier = Modifier.weight(1.2f)) {
                        Text("سال", style = MaterialTheme.typography.labelSmall)
                        OutlinedButton(
                            onClick = {
                                selectedYear = if (selectedYear < 1410) selectedYear + 1 else 1403
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedYear.toString())
                        }
                    }
                }

                // Time Picker
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ساعت سررسید:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ساعت", style = MaterialTheme.typography.labelSmall)
                        OutlinedButton(
                            onClick = { dueHour = (dueHour + 1) % 24 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("%02d".format(dueHour))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text("دقیقه", style = MaterialTheme.typography.labelSmall)
                        OutlinedButton(
                            onClick = { dueMinute = (dueMinute + 15) % 60 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("%02d".format(dueMinute))
                        }
                    }
                }

                // Alarm switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Alarm,
                            contentDescription = null,
                            tint = if (hasAlarm) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("تنظیم آلارم و هشدار صوتی", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("پخش زنگ و لرزش در زمان سررسید", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = hasAlarm, onCheckedChange = { hasAlarm = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val formattedDate = "%04d/%02d/%02d".format(selectedYear, selectedMonth, selectedDay)
                        val formattedTime = "%02d:%02d".format(dueHour, dueMinute)
                        onSave(
                            initialTask?.id ?: 0L,
                            title,
                            description,
                            category,
                            priority,
                            formattedDate,
                            formattedTime,
                            hasAlarm
                        )
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("task_save_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("ذخیره وظیفه")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("انصراف")
            }
        }
    )
}
