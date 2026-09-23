package com.example.ui.components

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.TaskCategories
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditDialog(
    task: TaskEntity? = null,
    initialDate: JalaliDate = JalaliCalendar.now(),
    onSave: (TaskEntity) -> Unit,
    onDismiss: () -> Unit,
    onDelete: ((TaskEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var category by remember { mutableStateOf(task?.category ?: "کاری") }
    var priority by remember { mutableStateOf(task?.priority ?: TaskPriority.MEDIUM) }
    var dueDateJalali by remember { mutableStateOf(task?.dueDateJalali ?: initialDate.formatNumeric(false)) }
    var dueTime by remember { mutableStateOf(task?.dueTime ?: "10:00") }
    var hasAlarm by remember { mutableStateOf(task?.hasAlarm ?: false) }
    var recurrence by remember { mutableStateOf(task?.recurrence ?: TaskRecurrence.NONE) }
    var showVoiceDialog by remember { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    val categories = listOf("کاری", "شخصی", "تحصیلی", "خرید", "سلامت", "عمومی")

    if (showDatePicker) {
        val parsed = JalaliDate.parse(dueDateJalali) ?: initialDate
        PersianDatePickerDialog(
            initialDate = parsed,
            onDateSelected = { selected ->
                dueDateJalali = selected.formatNumeric(false)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (task == null) "افزودن وظیفه جدید" else "ویرایش وظیفه",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    CreatorTagBadge()
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان وظیفه *") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { showVoiceDialog = true },
                            modifier = Modifier.testTag("task_edit_voice_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "تکمیل صوتی با هوش مصنوعی",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات (اختیاری)") },
                    maxLines = 3,
                    trailingIcon = {
                        VoiceDictationIconButton(
                            onSpokenText = { spoken ->
                                description = if (description.isBlank()) spoken else "$description $spoken"
                            },
                            promptFa = "توضیحات وظیفه را بیان کنید...",
                            contentDescription = "ثبت صوتی توضیحات با میکروفون",
                            tint = MaterialTheme.colorScheme.secondary,
                            testTag = "task_desc_voice_btn"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_description_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Date Picker Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "تاریخ",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("تاریخ سررسید", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = dueDateJalali,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Time Row with interactive TimePicker dialog
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = { dueTime = it },
                    label = { Text("ساعت انجام (مثال: 14:30)") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "زمان",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val parts = dueTime.split(":")
                                val initialHour = parts.getOrNull(0)?.toIntOrNull() ?: 10
                                val initialMinute = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        dueTime = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
                                    },
                                    initialHour,
                                    initialMinute,
                                    true
                                ).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = "انتخاب ساعت از ساعت عقربه‌ای",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_time_input")
                )

                // Quick Preset Time Chips
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "۰۹:۰۰" to "09:00",
                        "۱۲:۰۰" to "12:00",
                        "۱۶:۰۰" to "16:00",
                        "۲۰:۰۰" to "20:00"
                    ).forEach { (display, rawTime) ->
                        SuggestionChip(
                            onClick = { dueTime = rawTime },
                            label = { Text(display, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Priority Selection
                Text("اولویت وظیفه", style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskPriority.entries.forEach { p ->
                        val isSelected = (priority == p)
                        FilterChip(
                            selected = isSelected,
                            onClick = { priority = p },
                            label = { Text(p.titleFa, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Category Selection with Color Tagging
                Text("دسته‌بندی موضوعی و رنگ", style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskCategories.ALL_CATEGORIES.forEach { cat ->
                        val isSelected = (category == cat.titleFa)
                        FilterChip(
                            selected = isSelected,
                            onClick = { category = cat.titleFa },
                            label = { Text(cat.titleFa, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(cat.color, CircleShape)
                                )
                            },
                            modifier = Modifier.testTag("edit_category_${cat.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Recurrence Selection
                Text("تکرار خودکار", style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskRecurrence.entries.forEach { rec ->
                        FilterChip(
                            selected = recurrence == rec,
                            onClick = { recurrence = rec },
                            label = { Text(rec.titleFa, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Alarm switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("یادآور اعلان", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = hasAlarm,
                        onCheckedChange = { hasAlarm = it }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task != null && onDelete != null) {
                        TextButton(
                            onClick = { onDelete(task) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "حذف وظیفه",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (title.isNotBlank()) {
                                    onSave(
                                        TaskEntity(
                                            id = task?.id ?: 0,
                                            title = title.trim(),
                                            description = description.trim(),
                                            category = category,
                                            categoryColor = TaskCategories.getColorHex(category),
                                            priority = priority,
                                            dueDateJalali = dueDateJalali,
                                            dueTime = dueTime.ifBlank { null },
                                            isCompleted = task?.isCompleted ?: false,
                                            completedTimestamp = task?.completedTimestamp,
                                            hasAlarm = hasAlarm,
                                            recurrence = recurrence,
                                            parentRecurringTaskId = task?.parentRecurringTaskId
                                        )
                                    )
                                }
                            },
                            enabled = title.isNotBlank(),
                            modifier = Modifier.testTag("save_task_button")
                        ) {
                            Text("ذخیره")
                        }
                    }
                }
            }
        }
    }

    if (showVoiceDialog) {
        VoiceToTaskDialog(
            isOpen = showVoiceDialog,
            initialDate = initialDate,
            onDismiss = { showVoiceDialog = false },
            onSaveTask = { aiTask ->
                title = aiTask.title
                dueDateJalali = aiTask.dueDateJalali
                dueTime = aiTask.dueTime ?: dueTime
                priority = aiTask.priority
                category = aiTask.category
                hasAlarm = aiTask.hasAlarm
                showVoiceDialog = false
            }
        )
    }
}
