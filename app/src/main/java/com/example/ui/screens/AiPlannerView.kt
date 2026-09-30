package com.example.ui.screens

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
import com.example.ai.DayPlanner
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
import com.example.ui.screens.assistant.ExecutiveBriefingCard
import com.example.ui.screens.assistant.NlpTaskDictationTab
import com.example.ui.screens.assistant.SecretaryChatTab
import com.example.ui.screens.assistant.SecretaryTimeBlocksTab
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.example.R

enum class SecretaryTab(val titleFa: String) {
    CHAT("گفتگو"),
    TIME_BLOCKS("برنامه‌ریزی"),
    ADVISOR("مشاور و راهنما"),
    HEATMAP("هیت‌مپ بازدهی"),
    NLP_PARSER("ثبت صوتی"),
    IMAGE_GEN("خلق و ویرایش تصویر"),
    LIVE_VOICE("گفتگوی صوتی"),
    PROVIDER_SETTINGS("ارائه‌دهنده AI")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPlannerView(
    viewModel: TaskViewModel,
    assistantViewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val allTasks by viewModel.allTasks.collectAsState()
    val todayTasks by viewModel.todayTasks.collectAsState()
    val secretaryMessages by assistantViewModel.secretaryMessages.collectAsState()
    val isThinking by assistantViewModel.isSecretaryThinking.collectAsState()
    val recentVoiceCommands by assistantViewModel.recentVoiceCommands.collectAsState()
    val aiConfig by assistantViewModel.aiConfig.collectAsState()

    var selectedTab by remember { mutableStateOf(SecretaryTab.CHAT) }
    var chatInput by remember { mutableStateOf("") }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var showRecentVoiceCommandsSheet by remember { mutableStateOf(false) }
    var showAiSettingsDialog by remember { mutableStateOf(false) }
    var showAiMemoryDialog by remember { mutableStateOf(false) }
    var pendingCommandToRun by remember { mutableStateOf<String?>(null) }
    var taskToEditByHeatmap by remember { mutableStateOf<TaskEntity?>(null) }

    // Initialize greeting if empty
    LaunchedEffect(Unit) {
        assistantViewModel.initSecretaryGreetingIfNeeded()
    }

    // Generate executive briefing based on live task state
    val briefing = remember(allTasks, todayTasks) {
        DayPlanner.executiveBriefing(allTasks, todayTasks)
    }

    // Quick Prompt suggestions for the secretary
    val quickPrompts = listOf(
        "🔥 ساعات اوج بازدهی و هیت‌مپ من چیه؟",
        "🚀 برنامه‌ریزی دقیق ساعت‌به‌ساعت امروز",
        "🎯 تحلیل ماتریس آیزنهاور (فوری و مهم)",
        "📊 گزارش مدیریتی و وضعیت تسک‌ها",
        "⚠️ بررسی وظایف معوقه و مدیریت ریسک",
        "🧩 خرد کردن تسک‌های پیچیده به اقدامات اجرایی",
        "⏱️ تنظیم زمان‌بندی به روش پومودورو",
        "📅 قرارهای فردا و تقویم پیش‌رو",
        "☕ راهکار تمرکز عمیق ذهنی و انگیزه"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // --- Top Executive Header ---
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ai_planner_view_01),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(LowEmerald)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                CreatorTagBadge()
                            }
                            Text(
                                text = stringResource(R.string.ai_planner_view_02),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // AI Knowledge Base / Memory Button
                        IconButton(
                            onClick = { showAiMemoryDialog = true },
                            modifier = Modifier.testTag("btn_ai_memory_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Psychology,
                                contentDescription = stringResource(R.string.ai_planner_view_07),
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        // AI Provider & API Settings Button
                        IconButton(
                            onClick = { selectedTab = SecretaryTab.PROVIDER_SETTINGS },
                            modifier = Modifier.testTag("btn_ai_settings_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = stringResource(R.string.ai_planner_view_08),
                                tint = if (selectedTab == SecretaryTab.PROVIDER_SETTINGS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { showRecentVoiceCommandsSheet = true },
                            modifier = Modifier.testTag("btn_recent_voice_commands_sheet")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (recentVoiceCommands.isNotEmpty()) {
                                        Badge {
                                            Text("${recentVoiceCommands.size}")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = stringResource(R.string.ai_planner_view_09),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (selectedTab == SecretaryTab.CHAT) {
                            IconButton(
                                onClick = { showClearConfirmDialog = true },
                                modifier = Modifier.testTag("btn_clear_secretary_chat")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = stringResource(R.string.ai_planner_view_10),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // AI Active Provider & Model Indicator Badge (Clickable to change settings)
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedTab = SecretaryTab.PROVIDER_SETTINGS }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f) // long model ids used to push the link off screen
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.ai_planner_view_11, aiConfig.provider.displayNameFa, aiConfig.getEffectiveModel()),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_planner_view_03),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronLeft,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Mode Tabs
                ScrollableTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = Color.Transparent,
                    edgePadding = 8.dp,
                    divider = {}
                ) {
                    SecretaryTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = {
                                if (selectedTab != tab) {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                }
                                selectedTab = tab
                            },
                            text = {
                                Text(
                                    text = tab.titleFa,
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            },
                            icon = {
                                val icon = when (tab) {
                                    SecretaryTab.CHAT -> if (selectedTab == tab) Icons.Filled.Forum else Icons.Outlined.Forum
                                    SecretaryTab.TIME_BLOCKS -> if (selectedTab == tab) Icons.Filled.Timeline else Icons.Outlined.Timeline
                                    SecretaryTab.ADVISOR -> if (selectedTab == tab) Icons.Filled.Psychology else Icons.Outlined.Psychology
                                    SecretaryTab.HEATMAP -> if (selectedTab == tab) Icons.Filled.LocalFireDepartment else Icons.Outlined.LocalFireDepartment
                                    SecretaryTab.NLP_PARSER -> if (selectedTab == tab) Icons.Filled.Mic else Icons.Outlined.Mic
                                    SecretaryTab.IMAGE_GEN -> if (selectedTab == tab) Icons.Filled.Palette else Icons.Outlined.Palette
                                    SecretaryTab.LIVE_VOICE -> if (selectedTab == tab) Icons.Filled.GraphicEq else Icons.Outlined.GraphicEq
                                    SecretaryTab.PROVIDER_SETTINGS -> if (selectedTab == tab) Icons.Filled.Tune else Icons.Outlined.Tune
                                }
                                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        )
                    }
                }
            }
        }

        // --- Executive Daily Briefing Card (Shown on Chat, Time Blocks & Advisor tabs) ---
        if (selectedTab == SecretaryTab.CHAT || selectedTab == SecretaryTab.TIME_BLOCKS || selectedTab == SecretaryTab.ADVISOR) {
            ExecutiveBriefingCard(
                briefing = briefing,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // --- Main Tab Content with Smooth Transitions ---
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { subTabTransitionSpec() },
            label = "aiPlannerSubTabAnimatedContent",
            modifier = Modifier.weight(1f)
        ) { currentSubTab ->
            when (currentSubTab) {
                SecretaryTab.CHAT -> {
                    SecretaryChatTab(
                        messages = secretaryMessages,
                        isThinking = isThinking,
                        quickPrompts = quickPrompts,
                        input = chatInput,
                        allTasks = allTasks,
                        todayTasks = todayTasks,
                        currentModel = aiConfig.getEffectiveModel(),
                        onSelectModel = { selectedModel ->
                            assistantViewModel.saveGeminiConfig(aiConfig.getEffectiveApiKey(), selectedModel)
                        },
                        onInputChange = { chatInput = it },
                        onSendMessage = { text ->
                            assistantViewModel.sendSecretaryMessage(text)
                            chatInput = ""
                        },
                        onOpenVoiceDialog = { showVoiceDialog = true },
                        onSaveTask = { msgId, task ->
                            assistantViewModel.saveSuggestedTaskFromSecretary(msgId, task)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SecretaryTab.TIME_BLOCKS -> {
                    SecretaryTimeBlocksTab(
                        todayTasks = todayTasks,
                        onToggleTask = { task, completed ->
                            viewModel.toggleTaskCompletion(task, completed)
                        },
                        onAutoOptimizeSchedule = {
                            assistantViewModel.autoOptimizeTodaySchedule { count ->
                                Toast.makeText(
                                    context,
                                    if (count == 0) "وظیفهٔ بدون ساعتی برای زمان‌بندی نبود"
                                    else com.example.calendar.PersianText.toPersianDigits("$count وظیفه زمان‌بندی شد"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onTaskClick = { task ->
                            taskToEditByHeatmap = task
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SecretaryTab.ADVISOR -> {
                    SecretaryAdvisorTab(
                        allTasks = allTasks,
                        todayTasks = todayTasks,
                        onAdviceAction = { advice ->
                            when (advice.actionType) {
                                AdviceActionType.START_FOCUS -> {
                                    selectedTab = SecretaryTab.CHAT
                                    advice.targetTask?.let {
                                        assistantViewModel.sendSecretaryMessage("می‌خواهم روی کار «${it.title}» تمرکز کنم. لطفاً یک راهنمای اجرایی کوتاه برای شروع بده.")
                                    } ?: assistantViewModel.sendSecretaryMessage("🚀 برنامه‌ریزی دقیق ساعت‌به‌ساعت امروز")
                                }
                                AdviceActionType.AI_BREAKDOWN -> {
                                    selectedTab = SecretaryTab.CHAT
                                    advice.targetTask?.let {
                                        assistantViewModel.sendSecretaryMessage("لطفاً کار «${it.title}» را به ۴ اقدام اجرایی خرد کن.")
                                    } ?: assistantViewModel.sendSecretaryMessage("🧩 خرد کردن تسک‌های پیچیده به اقدامات اجرایی")
                                }
                                AdviceActionType.VIEW_EISENHOWER -> {
                                    selectedTab = SecretaryTab.CHAT
                                    assistantViewModel.sendSecretaryMessage("🎯 تحلیل ماتریس آیزنهاور (فوری و مهم)")
                                }
                                AdviceActionType.SCHEDULE_POMODORO -> {
                                    selectedTab = SecretaryTab.CHAT
                                    assistantViewModel.sendSecretaryMessage("⏱️ تنظیم زمان‌بندی به روش پومودورو")
                                }
                                AdviceActionType.NONE -> {}
                            }
                        },
                        onRequestAiAdvice = { category, onResult ->
                            assistantViewModel.requestCreativeAdvice(category) { result ->
                                onResult(result)
                            }
                        },
                        onSendToChat = { text ->
                            assistantViewModel.sendSecretaryMessage(text)
                            selectedTab = SecretaryTab.CHAT
                        },
                        isAiThinking = isThinking,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SecretaryTab.HEATMAP -> {
                    ProductivityHeatmap(
                        allTasks = allTasks,
                        onTaskClick = { task ->
                            taskToEditByHeatmap = task
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SecretaryTab.NLP_PARSER -> {
                    NlpTaskDictationTab(
                        viewModel = viewModel,
                        assistantViewModel = assistantViewModel,
                        pendingCommand = pendingCommandToRun,
                        onClearPendingCommand = { pendingCommandToRun = null },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SecretaryTab.IMAGE_GEN -> {
                    GeminiImagePlannerTab(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SecretaryTab.LIVE_VOICE -> {
                    VoiceChatTab(
                        assistantViewModel = assistantViewModel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SecretaryTab.PROVIDER_SETTINGS -> {
                    AiProviderSettingsScreen(
                        viewModel = assistantViewModel,
                        modifier = Modifier.fillMaxSize(),
                        onBack = { selectedTab = SecretaryTab.CHAT }
                    )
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
                assistantViewModel.sendSecretaryMessage("من کار «${task.title}» را برای تاریخ ${task.dueDateJalali} ثبت کردم.")
            },
            onOpenManualEdit = { task ->
                chatInput = "لطفاً این کار را بررسی و برایم تنظیم کن: ${task.title} برای ${task.dueDateJalali} ساعت ${task.dueTime ?: "نامشخص"}"
            },
            onVoiceCommandCaptured = { text ->
                assistantViewModel.addRecentVoiceCommand(text)
            }
        )
    }

    if (showRecentVoiceCommandsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRecentVoiceCommandsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                RecentVoiceCommandsSection(
                    commands = recentVoiceCommands,
                    onReRunCommand = { cmd ->
                        showRecentVoiceCommandsSheet = false
                        assistantViewModel.addRecentVoiceCommand(cmd.commandText, cmd.categoryHint)
                        pendingCommandToRun = cmd.commandText
                        selectedTab = SecretaryTab.NLP_PARSER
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
                    }
                )
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            icon = { Icon(Icons.Default.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.ai_planner_view_04)) },
            text = { Text(stringResource(R.string.ai_planner_view_05)) },
            confirmButton = {
                Button(onClick = {
                    assistantViewModel.clearSecretaryChat()
                    showClearConfirmDialog = false
                }) {
                    Text(stringResource(R.string.ai_planner_view_06))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirmDialog = false }) {
                    Text(stringResource(R.string.add_task_bottom_sheet_18))
                }
            }
        )
    }

    if (showAiSettingsDialog) {
        AiSettingsDialog(
            viewModel = assistantViewModel,
            onDismiss = { showAiSettingsDialog = false }
        )
    }

    if (showAiMemoryDialog) {
        AiMemoryDialog(
            viewModel = assistantViewModel,
            onDismiss = { showAiMemoryDialog = false }
        )
    }

    if (taskToEditByHeatmap != null) {
        TaskEditDialog(
            task = taskToEditByHeatmap,
            onDismiss = { taskToEditByHeatmap = null },
            onSave = { updatedTask ->
                viewModel.saveTask(updatedTask)
                taskToEditByHeatmap = null
            },
            onDelete = { toDelete ->
                viewModel.deleteTask(toDelete)
                taskToEditByHeatmap = null
            }
        )
    }
}
