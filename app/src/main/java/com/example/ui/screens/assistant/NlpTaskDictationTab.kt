package com.example.ui.screens.assistant

import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiTaskSuggestion
import com.example.ai.AssistantChatMessage
import com.example.ai.ChatRole
import com.example.ai.GeminiAiAssistant
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.RecentVoiceCommand
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.AiProviderType
import com.example.ui.AssistantViewModel
import com.example.ui.TaskViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.screens.SecretaryTab
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Tab 3: Quick NLP & Voice Task Dictation (Existing upgraded parser).
 */
@Composable
internal fun NlpTaskDictationTab(
    viewModel: TaskViewModel,
    assistantViewModel: AssistantViewModel,
    pendingCommand: String? = null,
    onClearPendingCommand: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val recentVoiceCommands by assistantViewModel.recentVoiceCommands.collectAsState()
    var currentlyRunningVoiceId by remember { mutableStateOf<String?>(null) }

    var userInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var suggestion by remember { mutableStateOf<AiTaskSuggestion?>(null) }
    var isSavedSnackbar by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pendingCommand) {
        pendingCommand?.let { cmdText ->
            userInput = cmdText
            isLoading = true
            coroutineScope.launch {
                suggestion = GeminiAiAssistant.analyzeTaskInput(cmdText)
                isLoading = false
                onClearPendingCommand()
            }
        }
    }

    var editTitle by remember { mutableStateOf("") }
    var editDateJalali by remember { mutableStateOf("") }
    var editDueTime by remember { mutableStateOf<String?>(null) }
    var editPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var editCategory by remember { mutableStateOf("عمومی") }
    var editHasAlarm by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(suggestion) {
        suggestion?.let { sug ->
            editTitle = sug.title
            editDateJalali = sug.suggestedDateJalali
            editDueTime = sug.suggestedTime.ifBlank { null }
            editPriority = sug.priority
            editCategory = sug.category
            editHasAlarm = sug.hasAlarm
        }
    }

    val samplePrompts = listOf(
        "جلسه کاری فردا ساعت ۴ عصر",
        "خرید دارو تا آخر هفته با اولویت بالا",
        "تماس با مشتری روز دوشنبه ساعت ۱۰:۳۰"
    )

    if (showDatePicker) {
        val parsed = JalaliDate.parse(editDateJalali) ?: JalaliCalendar.now()
        PersianDatePickerDialog(
            initialDate = parsed,
            onDateSelected = { selected ->
                editDateJalali = selected.formatNumeric(false)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.nlp_task_dictation_tab_01),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.nlp_task_dictation_tab_02),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    samplePrompts.forEach { prompt ->
                        SuggestionChip(
                            onClick = { userInput = prompt },
                            label = {
                                Text(
                                    text = prompt,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    placeholder = { Text(stringResource(R.string.nlp_task_dictation_tab_03)) },
                    maxLines = 3,
                    trailingIcon = {
                        IconButton(
                            onClick = { showVoiceDialog = true },
                            modifier = Modifier.testTag("ai_mic_icon_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = stringResource(R.string.nlp_task_dictation_tab_14),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_task_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (userInput.isNotBlank()) {
                                isLoading = true
                                assistantViewModel.addRecentVoiceCommand(userInput)
                                coroutineScope.launch {
                                    suggestion = GeminiAiAssistant.analyzeTaskInput(userInput)
                                    isLoading = false
                                }
                            }
                        },
                        enabled = userInput.isNotBlank() && !isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_analyze_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.gemini_smart_task_input_bar_04), fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.nlp_task_dictation_tab_04), fontSize = 13.sp)
                        }
                    }

                    FilledTonalButton(
                        onClick = { showVoiceDialog = true },
                        modifier = Modifier.testTag("ai_voice_button")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.nlp_task_dictation_tab_05), fontSize = 13.sp)
                    }
                }
            }
        }

        if (showVoiceDialog) {
            VoiceToTaskDialog(
                isOpen = showVoiceDialog,
                onDismiss = { showVoiceDialog = false },
                onSaveTask = { task ->
                    viewModel.saveTask(task)
                    isSavedSnackbar = true
                },
                onOpenManualEdit = { task ->
                    userInput = task.title
                    suggestion = AiTaskSuggestion(
                        title = task.title,
                        suggestedDateJalali = task.dueDateJalali,
                        suggestedTime = task.dueTime ?: "10:00",
                        priority = task.priority,
                        hasAlarm = task.hasAlarm,
                        category = task.category,
                        reasoning = "استخراج شده از گفتار صوتی شما با جمینای"
                    )
                },
                onVoiceCommandCaptured = { text ->
                    assistantViewModel.addRecentVoiceCommand(text)
                }
            )
        }

        // --- Recent Voice Commands Section ---
        Spacer(modifier = Modifier.height(16.dp))

        RecentVoiceCommandsSection(
            commands = recentVoiceCommands,
            onReRunCommand = { cmd ->
                userInput = cmd.commandText
                currentlyRunningVoiceId = cmd.id
                isLoading = true
                assistantViewModel.addRecentVoiceCommand(cmd.commandText, cmd.categoryHint)
                coroutineScope.launch {
                    suggestion = GeminiAiAssistant.analyzeTaskInput(cmd.commandText)
                    isLoading = false
                    currentlyRunningVoiceId = null
                }
            },
            onDeleteCommand = { cmd ->
                assistantViewModel.removeRecentVoiceCommand(cmd.id)
            },
            onClearAll = {
                assistantViewModel.clearRecentVoiceCommands()
            },
            onRestoreDefaults = {
                assistantViewModel.clearRecentVoiceCommands()
                RecentVoiceCommand.getDefaultInitialCommands().forEach {
                    assistantViewModel.addRecentVoiceCommand(it.commandText, it.categoryHint)
                }
            },
            currentlyRunningId = currentlyRunningVoiceId
        )

        Spacer(modifier = Modifier.height(16.dp))

        suggestion?.let { sug ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.nlp_task_dictation_tab_06),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = stringResource(R.string.nlp_task_dictation_tab_07),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text(stringResource(R.string.voice_result_content_02)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showDatePicker = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = stringResource(R.string.add_task_bottom_sheet_24),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(stringResource(R.string.nlp_task_dictation_tab_08), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = editDateJalali.ifBlank { "انتخاب تاریخ" },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    val parts = (editDueTime ?: "12:00").split(":")
                                    val h = parts.getOrNull(0)?.toIntOrNull() ?: 12
                                    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                    TimePickerDialog(
                                        context,
                                        { _, hourOfDay, minute ->
                                            editDueTime = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
                                        },
                                        h,
                                        m,
                                        true
                                    ).show()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = stringResource(R.string.nlp_task_dictation_tab_15),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(stringResource(R.string.nlp_task_dictation_tab_09), fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary)
                                    Text(
                                        text = editDueTime ?: "بدون ساعت",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(stringResource(R.string.nlp_task_dictation_tab_10), style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(
                                selected = editPriority == p,
                                onClick = { editPriority = p },
                                label = { Text(p.titleFa, fontSize = 11.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.nlp_task_dictation_tab_16, sug.reasoning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            if (editTitle.isNotBlank()) {
                                viewModel.saveTask(
                                    TaskEntity(
                                        title = editTitle.trim(),
                                        dueDateJalali = editDateJalali,
                                        dueTime = editDueTime,
                                        priority = editPriority,
                                        hasAlarm = editHasAlarm,
                                        category = editCategory
                                    )
                                )
                                isSavedSnackbar = true
                                userInput = ""
                                suggestion = null
                            }
                        },
                        enabled = editTitle.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.nlp_task_dictation_tab_11))
                    }
                }
            }
        }

        if (isSavedSnackbar) {
            Spacer(modifier = Modifier.height(12.dp))
            Snackbar(
                action = {
                    TextButton(onClick = { isSavedSnackbar = false }) {
                        Text(stringResource(R.string.nlp_task_dictation_tab_12))
                    }
                }
            ) {
                Text(stringResource(R.string.nlp_task_dictation_tab_13))
            }
        }
    }
}
