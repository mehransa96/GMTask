package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Share
import com.example.ui.util.shareText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskEntity
import com.example.ui.AssistantViewModel
import com.example.ui.TaskViewModel
import com.example.ui.components.AiMemoryDialog
import com.example.ui.components.TaskEditDialog
import com.example.ui.components.VoiceToTaskDialog
import com.example.ui.screens.assistant.SecretaryChatTab


/**
 * The assistant tab: a single, minimal chat with the secretary. Everything AI-related in the app
 * lives here (conversation, sentence → task, voice input, today's summary); the provider settings
 * and the assistant's memory are one tap away in the header.
 */
@Composable
fun AiPlannerView(
    viewModel: TaskViewModel,
    assistantViewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val messages by assistantViewModel.secretaryMessages.collectAsState()
    val greeting by assistantViewModel.secretaryGreeting.collectAsState()
    val isThinking by assistantViewModel.isSecretaryThinking.collectAsState()
    val aiConfig by assistantViewModel.aiConfig.collectAsState()
    val isCreatingTask by viewModel.isAiTaskCreating.collectAsState()
    val lastCreatedTask by viewModel.lastAiCreatedTask.collectAsState()
    val dailyPulse by viewModel.dailyPulse.collectAsState()
    val isPulseLoading by viewModel.isDailyPulseLoading.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val today by viewModel.today.collectAsState()
    // Suggestions follow the user's tasks ("۳ کار عقب‌افتاده را مرور کن").
    val starters = remember(allTasks, today) { com.example.ai.ChatStarters.build(allTasks, today) }

    var input by rememberSaveable { mutableStateOf("") }
    var taskMode by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showMemory by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showVoice by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }

    LaunchedEffect(Unit) { assistantViewModel.initSecretaryGreetingIfNeeded() }

    if (showSettings) {
        BackHandler { showSettings = false }
        AiProviderSettingsScreen(
            viewModel = assistantViewModel,
            modifier = modifier.fillMaxSize(),
            onBack = { showSettings = false }
        )
        return
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header: who you are talking to, which model, and three actions.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                Modifier.weight(1f).clickable { showSettings = true }.testTag("assistant_model_label")
            ) {
                Text("دستیار هوشمند", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${aiConfig.provider.displayNameFa} · ${aiConfig.getEffectiveModel()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { showMemory = true }, modifier = Modifier.testTag("btn_ai_memory_dialog")) {
                Icon(Icons.Outlined.Psychology, contentDescription = stringResource(R.string.ai_planner_view_07))
            }
            IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("btn_ai_settings_dialog")) {
                Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.ai_planner_view_08))
            }
            if (messages.any { it.role == com.example.ai.ChatRole.USER }) {
                IconButton(
                    onClick = { context.shareText(com.example.ai.conversationText(messages), "اشتراک‌گذاری گفتگو") },
                    modifier = Modifier.testTag("btn_share_conversation")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = "اشتراک‌گذاری کل گفتگو")
                }
            }
            IconButton(onClick = { showClearConfirm = true }, modifier = Modifier.testTag("btn_clear_secretary_chat")) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = stringResource(R.string.ai_planner_view_10))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SecretaryChatTab(
            messages = messages,
            greeting = greeting,
            isThinking = isThinking,
            starters = starters,
            input = input,
            onInputChange = { input = it },
            onSendMessage = { text ->
                assistantViewModel.sendSecretaryMessage(text)
                input = ""
            },
            onOpenVoiceDialog = { showVoice = true },
            onSaveTask = { msgId, task -> assistantViewModel.saveSuggestedTaskFromSecretary(msgId, task) },
            taskMode = taskMode,
            onTaskModeChange = { taskMode = it },
            onCreateTask = { text ->
                viewModel.createTaskWithGemini(text)
                input = ""
            },
            isCreatingTask = isCreatingTask,
            lastCreatedTask = lastCreatedTask,
            onDismissCreatedTask = viewModel::clearAiCreationFeedback,
            onEditCreatedTask = { editingTask = it },
            dailyPulse = dailyPulse,
            isPulseLoading = isPulseLoading,
            onRefreshPulse = viewModel::refreshDailyPulse,
            onOpenTask = { id -> editingTask = allTasks.firstOrNull { it.id == id } },
            onSaveAsNote = { reply ->
                assistantViewModel.saveReplyAsNote(reply) {
                    android.widget.Toast.makeText(context, "در یادداشت‌ها ذخیره شد", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.weight(1f)
        )
    }

    if (showVoice) {
        VoiceToTaskDialog(
            isOpen = true,
            onDismiss = { showVoice = false },
            onSaveTask = viewModel::saveTask,
            onOpenManualEdit = { editingTask = it },
            onVoiceCommandCaptured = { text -> viewModel.addRecentVoiceCommand(text) }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.ai_planner_view_04)) },
            text = { Text(stringResource(R.string.ai_planner_view_05)) },
            confirmButton = {
                TextButton(onClick = {
                    assistantViewModel.clearSecretaryChat()
                    showClearConfirm = false
                }, modifier = Modifier.testTag("btn_confirm_clear_chat")) { Text(stringResource(R.string.ai_planner_view_06)) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text(stringResource(R.string.add_task_bottom_sheet_18)) } }
        )
    }

    if (showMemory) AiMemoryDialog(viewModel = assistantViewModel, onDismiss = { showMemory = false })

    editingTask?.let { task ->
        TaskEditDialog(
            task = task,
            onDismiss = { editingTask = null },
            onSave = { updated ->
                viewModel.saveTask(updated)
                editingTask = null
            },
            onDelete = { toDelete ->
                viewModel.deleteTask(toDelete)
                viewModel.clearAiCreationFeedback()
                editingTask = null
            }
        )
    }
}
