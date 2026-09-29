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

enum class SecretaryTab(val titleFa: String) {
    CHAT("گفتگو"),
    TIME_BLOCKS("برنامه‌ریزی"),
    ADVISOR("مشاور و راهنما"),
    HEATMAP("هیت‌مپ بازدهی"),
    NLP_PARSER("ثبت صوتی"),
    IMAGE_GEN("خلق و ویرایش تصویر"),
    LIVE_VOICE("گفتگوی صوتی زنده"),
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
        GeminiAiAssistant.generateExecutiveBriefing(allTasks, todayTasks)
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
                                    text = "منشی و دستیار هوشمند GMTask",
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
                                text = "دستیار اجرایی، برنامه‌ریزی استراتژیک و مدیریت هوشمند وظایف",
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
                                contentDescription = "حافظه و شناخت دائمی هوش مصنوعی",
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
                                contentDescription = "تنظیمات مدل و API هوش مصنوعی",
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
                                    contentDescription = "دستورات صوتی اخیر",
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
                                    contentDescription = "شروع مجدد گفتگو",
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "مدل فعال: ${aiConfig.provider.displayNameFa} (${aiConfig.getEffectiveModel()})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "تنظیمات ارائه‌دهنده",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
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
                                Toast.makeText(context, "$count وظیفه امروز بر مبنای ریتم انرژی زمان‌بندی شد", Toast.LENGTH_SHORT).show()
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
                    GeminiLiveVoiceTab(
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
            title = { Text("شروع مجدد گفتگوی منشی") },
            text = { Text("آیا مایلید سابقه این گفتگو پاک شده و پیام خوش‌آمدگویی و آمار جدید منشی بارگذاری شود؟") },
            confirmButton = {
                Button(onClick = {
                    assistantViewModel.clearSecretaryChat()
                    showClearConfirmDialog = false
                }) {
                    Text("شروع مجدد")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirmDialog = false }) {
                    Text("انصراف")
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

/**
 * Top Executive Briefing Card summarizing current day status and encouragement.
 */
@Composable
private fun ExecutiveBriefingCard(
    briefing: com.example.ai.ExecutiveBriefing,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = briefing.greeting,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = briefing.productivityScoreText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Motivational quote / nudge
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = briefing.motivationalQuote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Stat pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatBadge(
                    label = "در انتظار",
                    count = briefing.pendingCount,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = "فوری/مهم",
                    count = briefing.highPriorityCount,
                    containerColor = if (briefing.highPriorityCount > 0) UrgentRed.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                    textColor = if (briefing.highPriorityCount > 0) UrgentRed else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = "تکمیل‌شده",
                    count = briefing.completedCount,
                    containerColor = if (briefing.completedCount > 0) LowEmerald.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                    textColor = if (briefing.completedCount > 0) LowEmerald else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (briefing.overdueCount > 0) {
                    StatBadge(
                        label = "معوقه",
                        count = briefing.overdueCount,
                        containerColor = HighOrange.copy(alpha = 0.15f),
                        textColor = HighOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    count: Int,
    containerColor: Color,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = textColor.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * Tab 1: Interactive Secretary Chat with task drafting and encouragement.
 */
@Composable
private fun SecretaryChatTab(
    messages: List<AssistantChatMessage>,
    isThinking: Boolean,
    quickPrompts: List<String>,
    input: String,
    allTasks: List<TaskEntity>,
    todayTasks: List<TaskEntity>,
    currentModel: String = "gemini-3.5-flash",
    onSelectModel: (String) -> Unit = {},
    onInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onOpenVoiceDialog: () -> Unit,
    onSaveTask: (String, TaskEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    val modelTiers = listOf(
        Triple("gemini-3.5-flash", "🌟 عمومی (3.5 Flash)", "پاسخ متوازن و هوشمند"),
        Triple("gemini-3.1-pro-preview", "🧠 استدلال پیچیده (3.1 Pro)", "مخصوص کارهای پیچیده و تحلیل عمیق"),
        Triple("gemini-3.1-flash-lite-preview", "⚡ بسیار سریع (3.1 Lite)", "پاسخ‌دهی آنی و سریع")
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Model Tier Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "سطح مدل:",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            modelTiers.forEach { (modelKey, label, tooltip) ->
                val isSelected = currentModel == modelKey || (currentModel.isEmpty() && modelKey == "gemini-3.5-flash")
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        onSelectModel(modelKey)
                    },
                    label = { Text(label, fontSize = 10.5.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.pressScaleEffect(pressedScale = 0.95f)
                )
            }
        }

        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                SuggestionChip(
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        onSendMessage(prompt)
                    },
                    label = {
                        Text(text = prompt, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.pressScaleEffect(pressedScale = 0.94f)
                )
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            // Context-Aware Advice Card at the top of the chat
            item(key = "contextual_advice_card") {
                ContextAwareAdviceSection(
                    allTasks = allTasks,
                    todayTasks = todayTasks,
                    onActionClick = { advice ->
                        when (advice.actionType) {
                            AdviceActionType.START_FOCUS -> {
                                advice.targetTask?.let {
                                    onSendMessage("می‌خواهم روی کار «${it.title}» تمرکز کنم. لطفاً یک راهنمای اجرایی کوتاه برای شروع بده.")
                                } ?: onSendMessage("🚀 برنامه‌ریزی دقیق ساعت‌به‌ساعت امروز")
                            }
                            AdviceActionType.AI_BREAKDOWN -> {
                                advice.targetTask?.let {
                                    onSendMessage("لطفاً کار «${it.title}» را به ۴ اقدام اجرایی خرد کن.")
                                } ?: onSendMessage("🧩 خرد کردن تسک‌های پیچیده به اقدامات اجرایی")
                            }
                            AdviceActionType.VIEW_EISENHOWER -> {
                                onSendMessage("🎯 تحلیل ماتریس آیزنهاور (فوری و مهم)")
                            }
                            AdviceActionType.SCHEDULE_POMODORO -> {
                                onSendMessage("⏱️ تنظیم زمان‌بندی به روش پومودورو")
                            }
                            AdviceActionType.NONE -> {}
                        }
                    },
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            items(messages, key = { it.id }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onSaveTask = { task -> onSaveTask(msg.id, task) },
                    modifier = Modifier.animateItem()
                )
            }

            if (isThinking) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .animateItem()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .pulseGlow(color = MaterialTheme.colorScheme.primary, durationMillis = 900),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "دستیار هوشمند GMTask در حال پردازش و استخراج اقدامات...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Input Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        onOpenVoiceDialog()
                    },
                    modifier = Modifier
                        .pressScaleEffect(0.92f)
                        .testTag("btn_secretary_voice")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "بیان صوتی به منشی",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = { Text("از منشی بپرسید یا قرار جدید ثبت کنید...", fontSize = 12.sp) },
                    maxLines = 3,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_secretary_chat")
                )

                val isSendActive = input.isNotBlank() && !isThinking
                val sendBtnColor by animateColorAsState(
                    targetValue = if (isSendActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                    label = "sendBtnColor"
                )

                IconButton(
                    onClick = {
                        if (isSendActive) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            onSendMessage(input)
                        }
                    },
                    enabled = isSendActive,
                    modifier = Modifier.testTag("btn_send_secretary_chat")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = sendBtnColor,
                        modifier = Modifier
                            .size(40.dp)
                            .pressScaleEffect(pressedScale = 0.92f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "ارسال پیام",
                                tint = if (isSendActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: AssistantChatMessage,
    onSaveTask: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == ChatRole.USER
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = alignment
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 0.96f)
        ) {
            if (!isUser) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .padding(top = 2.dp, end = 8.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isUser) 16.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 16.dp
                ),
                color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                tonalElevation = if (isUser) 1.dp else 3.dp,
                border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = if (isUser) Modifier.widthIn(max = 320.dp) else Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!isUser) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "دستیار هوشمند GMTask",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(message.content))
                                    Toast.makeText(context, "متن در کلیپ‌بورد کپی شد", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "کپی پاسخ",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(bottom = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            thickness = 0.5.dp
                        )
                    }

                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        lineHeight = 22.sp
                    )

                    // If assistant drafted a task/meeting to create:
                    message.suggestedTask?.let { task ->
                        Spacer(modifier = Modifier.height(10.dp))
                        DraftedTaskCard(
                            task = task,
                            isSaved = message.isTaskSaved,
                            onSave = { onSaveTask(task) }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatTime(message.timestamp),
                        fontSize = 9.sp,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftedTaskCard(
    task: TaskEntity,
    isSaved: Boolean,
    onSave: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = task.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when (task.priority) {
                        TaskPriority.URGENT -> UrgentRed.copy(alpha = 0.2f)
                        TaskPriority.HIGH -> HighOrange.copy(alpha = 0.2f)
                        TaskPriority.MEDIUM -> MediumAmber.copy(alpha = 0.2f)
                        TaskPriority.LOW -> LowEmerald.copy(alpha = 0.2f)
                    }
                ) {
                    Text(
                        text = task.priority.titleFa,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (task.priority) {
                            TaskPriority.URGENT -> UrgentRed
                            TaskPriority.HIGH -> HighOrange
                            TaskPriority.MEDIUM -> MediumAmber
                            TaskPriority.LOW -> LowEmerald
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📅 ${task.dueDateJalali}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                task.dueTime?.let {
                    Text(
                        text = "⏰ $it",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "📂 ${task.category}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onSave,
                enabled = !isSaved,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSaved) LowEmerald else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isSaved) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("در وظایف ثبت شد", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("افزودن مستقیم به برنامه و آلارم", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Tab 2: Smart Daily Time Blocking (Morning, Afternoon, Evening Energy Flow).
 */
@Composable
private fun SecretaryTimeBlocksTab(
    todayTasks: List<TaskEntity>,
    onToggleTask: (TaskEntity, Boolean) -> Unit,
    onAutoOptimizeSchedule: () -> Unit,
    onTaskClick: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val blocks = remember(todayTasks) {
        GeminiAiAssistant.smartScheduleDay(todayTasks)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // AI Auto-Scheduling Action Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "تنظیم و چیدمان خودکار برنامه امروز با هوش مصنوعی",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "منشی هوشمند وظایف امروز شما را بر مبنای ساعات اوج انرژی بیولوژیکی (کارهای دشوار و فوری در صبح، اجرایی در ظهر، جمع‌بندی در عصر) ساعت‌بندی و زمان‌بندی می‌کند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onAutoOptimizeSchedule,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_auto_optimize_schedule")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("زمان‌بندی هوشمند وظایف امروز", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Timeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "منشی تسک‌های امروز شما را بر مبنای بازه‌های زمانی و اوج انرژی تفکیک کرده است تا بازدهی حداکثری داشته باشید.",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp
                    )
                }
            }
        }

        items(blocks) { block ->
            TimeBlockCard(
                block = block,
                onToggleTask = onToggleTask,
                onTaskClick = onTaskClick
            )
        }
    }
}

@Composable
private fun TimeBlockCard(
    block: com.example.ai.DayScheduleTimeBlock,
    onToggleTask: (TaskEntity, Boolean) -> Unit,
    onTaskClick: (TaskEntity) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = block.timeSlot,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = block.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (block.tasks.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "هیچ وظیفه‌ای برای این بازه ثبت نشده است. فرصتی برای کارهای جاری یا تنفس کوتاه.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(10.dp),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                block.tasks.forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onTaskClick(task) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = task.isCompleted,
                            onCheckedChange = { onToggleTask(task, it) },
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                task.dueTime?.let {
                                    Text("ساعت $it", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(task.category, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.TipsAndUpdates,
                    contentDescription = null,
                    tint = HighOrange,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "نکته منشی: ${block.energyTip}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }
    }
}

/**
 * Tab 3: Quick NLP & Voice Task Dictation (Existing upgraded parser).
 */
@Composable
private fun NlpTaskDictationTab(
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
            editDueTime = sug.suggestedTime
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
                        text = "تبدیل متن و گفتار به تسک هوشمند",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "کارهای خود را به زبان عامیانه بنویسید یا از پیشنهادهای آماده زیر استفاده کنید:",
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
                    placeholder = { Text("متن وظیفه را بنویسید یا دکمه میکروفون را لمس کنید...") },
                    maxLines = 3,
                    trailingIcon = {
                        IconButton(
                            onClick = { showVoiceDialog = true },
                            modifier = Modifier.testTag("ai_mic_icon_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "بیان صوتی وظیفه",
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
                            Text("در حال تحلیل...", fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تحلیل متن", fontSize = 13.sp)
                        }
                    }

                    FilledTonalButton(
                        onClick = { showVoiceDialog = true },
                        modifier = Modifier.testTag("ai_voice_button")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("دستور صوتی", fontSize = 13.sp)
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
                                text = "پیش‌نمایش تعاملی وظیفه",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "قابل ویرایش با لمس",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("عنوان وظیفه") },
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
                                    contentDescription = "انتخاب تاریخ",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text("تاریخ (لمس برای تغییر)", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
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
                                    contentDescription = "انتخاب ساعت",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text("ساعت (لمس برای تغییر)", fontSize = 10.sp, color = MaterialTheme.colorScheme.secondary)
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

                    Text("اولویت استخراج‌شده (لمس برای تغییر)", style = MaterialTheme.typography.labelSmall)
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
                            text = "تحلیل هوش مصنوعی: ${sug.reasoning}",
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
                        Text("تایید و ذخیره در وظایف")
                    }
                }
            }
        }

        if (isSavedSnackbar) {
            Spacer(modifier = Modifier.height(12.dp))
            Snackbar(
                action = {
                    TextButton(onClick = { isSavedSnackbar = false }) {
                        Text("باشه")
                    }
                }
            ) {
                Text("وظیفه با موفقیت ذخیره و در برنامه‌ریزی درج گردید.")
            }
        }
    }
}

private fun formatTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
