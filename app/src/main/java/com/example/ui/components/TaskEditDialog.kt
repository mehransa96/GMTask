package com.example.ui.components

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.util.TaskTimeInput
import com.example.util.TaskActions
import com.example.ui.util.shareText
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.ui.util.pressScaleEffect
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.example.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditDialog(
    task: TaskEntity? = null,
    initialDate: JalaliDate = JalaliCalendar.now(),
    onSave: (TaskEntity) -> Unit,
    onDismiss: () -> Unit,
    onDelete: ((TaskEntity) -> Unit)? = null,
    /** Tags already used by other tasks, offered as one-tap suggestions. */
    tagSuggestions: List<String> = emptyList(),
    /** Saves an open copy of the task; shown in the menu when set (existing tasks only). */
    onDuplicate: ((TaskEntity) -> Unit)? = null,
    /** Opens the focus timer for the task; shown in the menu when set (existing tasks only). */
    onStartFocus: ((TaskEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var category by remember { mutableStateOf(task?.category ?: "کاری") }
    var priority by remember { mutableStateOf(task?.priority ?: TaskPriority.MEDIUM) }
    var dueDateJalali by remember { mutableStateOf(task?.dueDateJalali ?: initialDate.formatNumeric(false)) }
    var dueTime by remember { mutableStateOf(task?.dueTime ?: "") }
    var hasAlarm by remember { mutableStateOf(task?.hasAlarm ?: false) }
    var tags by remember { mutableStateOf(task?.tags ?: "") }

    // Recurrence state
    var recurrence by remember { mutableStateOf(task?.recurrence ?: TaskRecurrence.NONE) }
    var recurrenceInterval by remember { mutableIntStateOf(task?.recurrenceInterval ?: 1) }
    var selectedDaysOfWeek by remember {
        mutableStateOf(
            task?.recurrenceDaysOfWeek?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.toSet()
                ?: emptySet()
        )
    }
    var hasEndDate by remember { mutableStateOf(!task?.recurrenceEndDateJalali.isNullOrBlank()) }
    var recurrenceEndDateJalali by remember {
        mutableStateOf(task?.recurrenceEndDateJalali ?: initialDate.plusDays(30).formatNumeric(false))
    }

    var formError by remember { mutableStateOf<TaskFormError?>(null) }
    fun formFields() = TaskFormFields(
        title = title,
        description = description,
        category = category,
        categoryColor = TaskCategories.getColorHex(category),
        priority = priority,
        dueDateJalali = dueDateJalali,
        dueTimeInput = dueTime,
        hasAlarm = hasAlarm,
        recurrence = recurrence,
        recurrenceInterval = recurrenceInterval,
        daysOfWeek = selectedDaysOfWeek,
        hasEndDate = hasEndDate,
        recurrenceEndDateJalali = recurrenceEndDateJalali,
        tags = tags
    )
    // A form-level error goes away as soon as the user changes what caused it.
    LaunchedEffect(title, dueDateJalali, recurrence, hasEndDate, recurrenceEndDateJalali) {
        if (formError != TaskFormError.INVALID_TIME) formError = null
    }

    var showVoiceDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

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

    if (showEndDatePicker) {
        val parsedEnd = JalaliDate.parse(recurrenceEndDateJalali) ?: initialDate.plusDays(30)
        PersianDatePickerDialog(
            initialDate = parsedEnd,
            onDateSelected = { selected ->
                recurrenceEndDateJalali = selected.formatNumeric(false)
                showEndDatePicker = false
            },
            onDismiss = { showEndDatePicker = false }
        )
    }

    var isDialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isDialogVisible = true
    }
    val dialogScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDialogVisible) 1.0f else 0.92f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
        ),
        label = "dialogEntranceScale"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .graphicsLayer {
                    scaleX = dialogScale
                    scaleY = dialogScale
                }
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
                        text = if (task == null) stringResource(R.string.task_edit_dialog_20) else stringResource(R.string.task_edit_dialog_21),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (task == null) {
                        CreatorTagBadge()
                    } else {
                        TaskEditMenu(
                            onDuplicate = onDuplicate?.let { { it(task) } },
                            onShare = {
                                context.shareText(TaskActions.shareText(task, JalaliCalendar.now()), "اشتراک‌گذاری وظیفه")
                            },
                            onStartFocus = onStartFocus?.let { { it(task) } }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.add_task_bottom_sheet_03)) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { showVoiceDialog = true },
                            modifier = Modifier.testTag("task_edit_voice_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = stringResource(R.string.task_edit_dialog_12),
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
                    label = { Text(stringResource(R.string.task_edit_dialog_01)) },
                    maxLines = 6,
                    trailingIcon = {
                        VoiceDictationIconButton(
                            onSpokenText = { spoken ->
                                description = if (description.isBlank()) spoken else "$description $spoken"
                            },
                            promptFa = "توضیحات وظیفه را بیان کنید...",
                            contentDescription = stringResource(R.string.task_edit_dialog_13),
                            tint = MaterialTheme.colorScheme.secondary,
                            testTag = "task_desc_voice_btn"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_description_input")
                )
                TextButton(
                    onClick = { description = com.example.util.NoteChecklist.appendItem(description) },
                    modifier = Modifier.testTag("btn_edit_add_subtask")
                ) {
                    Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("افزودن زیرکار", fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(10.dp))
                TagInputField(value = tags, onValueChange = { tags = it }, suggestions = tagSuggestions)

                Spacer(modifier = Modifier.height(14.dp))

                // Date Picker Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showDatePicker = true }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = stringResource(R.string.task_edit_dialog_14),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.add_task_bottom_sheet_06), style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = JalaliDate.parse(dueDateJalali)?.formatDetailed() ?: dueDateJalali,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("task_edit_due_date")
                        )
                    }
                }
                // One-tap postpone, relative to today (a past task moves forward, not further back).
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    val today = remember { JalaliCalendar.now() }
                    listOf("امروز" to 0, "فردا" to 1, "پس‌فردا" to 2, "هفته بعد" to 7).forEach { (label, days) ->
                        val target = today.plusDays(days).formatNumeric(false)
                        FilterChip(
                            selected = dueDateJalali == target,
                            onClick = { dueDateJalali = target },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("task_edit_date_$days")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Time Row with interactive TimePicker dialog
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = {
                        dueTime = it
                        if (formError == TaskFormError.INVALID_TIME) formError = null
                    },
                    label = { Text(stringResource(R.string.task_edit_dialog_02)) },
                    isError = formError == TaskFormError.INVALID_TIME,
                    supportingText = if (formError == TaskFormError.INVALID_TIME) {
                        { Text(TaskFormError.INVALID_TIME.messageFa) }
                    } else null,
                    placeholder = { Text(stringResource(R.string.task_edit_dialog_03)) },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = stringResource(R.string.task_edit_dialog_15),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (dueTime.isNotBlank()) {
                                IconButton(onClick = { dueTime = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.task_edit_dialog_16),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val parts = ((TaskTimeInput.parse(dueTime) as? TaskTimeInput.Result.Valid)?.hhmm ?: "").split(":")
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
                                    contentDescription = stringResource(R.string.task_edit_dialog_17),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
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
                        "صبح (۰۹:۰۰)" to "09:00",
                        "ظهر (۱۲:۰۰)" to "12:00",
                        "عصر (۱۶:۰۰)" to "16:00",
                        "شب (۲۰:۰۰)" to "20:00",
                        "بدون ساعت (تمام روز)" to ""
                    ).forEach { (display, rawTime) ->
                        SuggestionChip(
                            onClick = { dueTime = rawTime },
                            label = { Text(display, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Priority Selection
                Text(stringResource(R.string.add_task_bottom_sheet_14), style = MaterialTheme.typography.labelSmall)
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
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                priority = p
                            },
                            label = { Text(p.titleFa, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.pressScaleEffect(0.96f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Category Selection with Color Tagging
                Text(stringResource(R.string.task_edit_dialog_04), style = MaterialTheme.typography.labelSmall)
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
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                category = cat.titleFa
                            },
                            label = { Text(cat.titleFa, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(cat.color, CircleShape)
                                )
                            },
                            modifier = Modifier
                                .pressScaleEffect(0.96f)
                                .testTag("edit_category_${cat.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // =================================================================================
                // RECURRING TASK CONFIGURATION SECTION
                // =================================================================================
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, if (recurrence != TaskRecurrence.NONE) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Repeat,
                                    contentDescription = null,
                                    tint = if (recurrence != TaskRecurrence.NONE) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.task_edit_dialog_05),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (recurrence != TaskRecurrence.NONE) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Recurrence Type Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TaskRecurrence.entries.forEach { rec ->
                                FilterChip(
                                    selected = recurrence == rec,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        recurrence = rec
                                        if (rec == TaskRecurrence.WEEKLY && selectedDaysOfWeek.isEmpty()) {
                                            val currentDay = JalaliDate.parse(dueDateJalali)?.let {
                                                JalaliCalendar.getDayOfWeek(it.year, it.month, it.day)
                                            } ?: 0
                                            selectedDaysOfWeek = setOf(currentDay)
                                        }
                                    },
                                    label = { Text(rec.titleFa, fontSize = 11.sp, fontWeight = if (recurrence == rec) FontWeight.Bold else FontWeight.Normal) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .pressScaleEffect(0.96f)
                                )
                            }
                        }

                        // Detailed recurrence options (shown when recurrence is not NONE)
                        AnimatedVisibility(
                            visible = recurrence != TaskRecurrence.NONE,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )

                                // Interval Selector
                                val unitText = when (recurrence) {
                                    TaskRecurrence.DAILY -> stringResource(R.string.task_edit_dialog_22)
                                    TaskRecurrence.WEEKLY -> stringResource(R.string.task_edit_dialog_23)
                                    TaskRecurrence.MONTHLY -> stringResource(R.string.task_edit_dialog_24)
                                    TaskRecurrence.NONE -> ""
                                }
                                Text(
                                    text = stringResource(R.string.task_edit_dialog_18, unitText),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(1, 2, 3, 4).forEach { intervalOption ->
                                        FilterChip(
                                            selected = recurrenceInterval == intervalOption,
                                            onClick = { recurrenceInterval = intervalOption },
                                            label = {
                                                Text(
                                                    stringResource(R.string.task_edit_dialog_19, intervalOption, unitText),
                                                    fontSize = 11.sp,
                                                    fontWeight = if (recurrenceInterval == intervalOption) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        )
                                    }
                                }

                                // Weekly: Days of Week Multi-Selection
                                if (recurrence == TaskRecurrence.WEEKLY) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.task_edit_dialog_06),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val dayMap = listOf(
                                            0 to "شنبه",
                                            1 to "۱ش",
                                            2 to "۲ش",
                                            3 to "۳ش",
                                            4 to "۴ش",
                                            5 to "۵ش",
                                            6 to "جمعه"
                                        )
                                        dayMap.forEach { (dayIdx, label) ->
                                            val isDaySelected = selectedDaysOfWeek.contains(dayIdx)
                                            FilterChip(
                                                selected = isDaySelected,
                                                onClick = {
                                                    selectedDaysOfWeek = if (isDaySelected) {
                                                        if (selectedDaysOfWeek.size > 1) selectedDaysOfWeek - dayIdx else selectedDaysOfWeek
                                                    } else {
                                                        selectedDaysOfWeek + dayIdx
                                                    }
                                                },
                                                label = { Text(label, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // End Date Toggle & Picker
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.task_edit_dialog_07),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Switch(
                                        checked = hasEndDate,
                                        onCheckedChange = { hasEndDate = it }
                                    )
                                }

                                if (hasEndDate) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showEndDatePicker = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Event,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(stringResource(R.string.task_edit_dialog_08), style = MaterialTheme.typography.labelSmall)
                                            }
                                            Text(
                                                text = recurrenceEndDateJalali,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                // Recurrence Live Summary Badge
                                Spacer(modifier = Modifier.height(8.dp))
                                val daysOfWeekStr = if (recurrence == TaskRecurrence.WEEKLY && selectedDaysOfWeek.isNotEmpty()) {
                                    selectedDaysOfWeek.sorted().joinToString(",")
                                } else null
                                val summary = recurrence.getSummary(
                                    interval = recurrenceInterval,
                                    daysOfWeek = daysOfWeekStr,
                                    endDateJalali = if (hasEndDate) recurrenceEndDateJalali else null
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = summary,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Alarm switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.task_edit_dialog_09), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = hasAlarm,
                        onCheckedChange = { hasAlarm = it }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // The time error is shown on its field; other validation errors appear here.
                formError?.takeIf { it != TaskFormError.INVALID_TIME }?.let { error ->
                    Text(
                        text = error.messageFa,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task != null && onDelete != null) {
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDelete(task)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.pressScaleEffect(0.95f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.minimal_task_list_04),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.task_edit_dialog_10))
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.pressScaleEffect(0.95f)
                        ) {
                            Text(stringResource(R.string.add_task_bottom_sheet_18))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val fields = formFields()
                                val error = TaskForm.validate(fields)
                                if (error != null) {
                                    formError = error
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSave(TaskForm.build(task, fields))
                                }
                            },
                            enabled = title.isNotBlank(),
                            modifier = Modifier
                                .pressScaleEffect(0.95f)
                                .testTag("save_task_button")
                        ) {
                            Text(stringResource(R.string.task_edit_dialog_11))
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

/** ⋮ menu of an existing task: duplicate, share, focus timer. */
@Composable
private fun TaskEditMenu(onDuplicate: (() -> Unit)?, onShare: () -> Unit, onStartFocus: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("task_edit_menu")) {
            Icon(Icons.Default.MoreVert, contentDescription = "گزینه‌های وظیفه")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onStartFocus != null) {
                DropdownMenuItem(
                    text = { Text("تایمر تمرکز") },
                    leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null) },
                    onClick = { open = false; onStartFocus() },
                    modifier = Modifier.testTag("menu_focus_task")
                )
            }
            if (onDuplicate != null) {
                DropdownMenuItem(
                    text = { Text("تکثیر وظیفه") },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                    onClick = { open = false; onDuplicate() },
                    modifier = Modifier.testTag("menu_duplicate_task")
                )
            }
            DropdownMenuItem(
                text = { Text("اشتراک‌گذاری") },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                onClick = { open = false; onShare() },
                modifier = Modifier.testTag("menu_share_task")
            )
        }
    }
}
