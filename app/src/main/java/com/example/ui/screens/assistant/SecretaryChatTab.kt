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
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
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
import androidx.compose.ui.res.stringResource
import com.example.R

/** A starter shown on the empty chat: a short label and the message it sends. */
internal data class ChatStarter(val label: String, val prompt: String)

/**
 * The assistant screen: one conversation with the secretary. Everything AI-related lives here,
 * so the task list stays a plain list:
 *  - chat with the configured provider (offline answers when none is configured);
 *  - "new task" mode: a sentence ("جلسه با تیم فردا ساعت ۱۰") becomes a task;
 *  - voice input (the mic opens voice-to-task);
 *  - today's summary (Daily Pulse) and conversation starters while the chat is empty.
 */
@Composable
internal fun SecretaryChatTab(
    messages: List<AssistantChatMessage>,
    greeting: String,
    isThinking: Boolean,
    starters: List<ChatStarter>,
    input: String,
    onInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onOpenVoiceDialog: () -> Unit,
    onSaveTask: (String, TaskEntity) -> Unit,
    taskMode: Boolean,
    onTaskModeChange: (Boolean) -> Unit,
    onCreateTask: (String) -> Unit,
    isCreatingTask: Boolean,
    lastCreatedTask: TaskEntity?,
    onDismissCreatedTask: () -> Unit,
    onEditCreatedTask: (TaskEntity) -> Unit,
    dailyPulse: com.example.ai.DailyPulse?,
    isPulseLoading: Boolean,
    onRefreshPulse: () -> Unit,
    onOpenTask: (Long) -> Unit,
    /** Saves an assistant reply in the notes. */
    onSaveAsNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val listState = rememberLazyListState()
    // Only the greeting so far: show the summary and starters instead of an empty thread.
    val isFresh = messages.count { it.role == ChatRole.USER } == 0

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty() && !isFresh) listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            if (isFresh && greeting.isNotBlank()) {
                item(key = "greeting") {
                    ChatMessageBubble(
                        message = remember(greeting) { AssistantChatMessage(id = "greeting", role = ChatRole.ASSISTANT, content = greeting) },
                        onSaveTask = {},
                        showTime = false,
                        modifier = Modifier.testTag("chat_greeting")
                    )
                }
            }
            items(messages, key = { it.id }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onSaveTask = { task -> onSaveTask(msg.id, task) },
                    onSaveAsNote = onSaveAsNote,
                    modifier = Modifier.animateItem()
                )
            }

            if (isFresh) {
                item(key = "daily_pulse") {
                    DailyPulseWidget(
                        dailyPulse = dailyPulse,
                        isLoading = isPulseLoading,
                        onRefresh = onRefreshPulse,
                        onDeadlineClick = onOpenTask,
                        onAddNewTask = { onTaskModeChange(true) },
                        onOpenAiAssistant = { onSendMessage("🚀 برنامه‌ریزی دقیق ساعت‌به‌ساعت امروز") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item(key = "starters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "پیشنهاد برای شروع",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        starters.forEach { starter ->
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    onSendMessage(starter.prompt)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().testTag("chat_starter")
                            ) {
                                Text(
                                    starter.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isThinking) {
                item(key = "thinking") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp).animateItem()
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.secretary_chat_tab_02),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Result of the last "new task" request, with a quick way to adjust it.
        AnimatedVisibility(visible = lastCreatedTask != null) {
            lastCreatedTask?.let { task ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("وظیفه ثبت شد: ${task.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                com.example.calendar.PersianText.toPersianDigits(task.dueDateJalali + (task.dueTime?.let { " • $it" } ?: "")),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        TextButton(onClick = { onEditCreatedTask(task) }) { Text("ویرایش") }
                        IconButton(onClick = onDismissCreatedTask) { Icon(Icons.Default.Close, contentDescription = "بستن", modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }

        // Composer: mode switch, mic, text, send.
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !taskMode,
                        onClick = { onTaskModeChange(false) },
                        label = { Text("گفتگو", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("chat_mode_chat")
                    )
                    FilterChip(
                        selected = taskMode,
                        onClick = { onTaskModeChange(true) },
                        label = { Text("وظیفه جدید", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Outlined.AddTask, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("chat_mode_task")
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onOpenVoiceDialog, modifier = Modifier.testTag("btn_secretary_voice")) {
                        Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.secretary_chat_tab_07), tint = MaterialTheme.colorScheme.primary)
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = onInputChange,
                        placeholder = {
                            Text(
                                if (taskMode) "مثلاً: جلسه با تیم فردا ساعت ۱۰" else stringResource(R.string.secretary_chat_tab_03),
                                fontSize = 13.sp
                            )
                        },
                        maxLines = 4,
                        // The keyboard's send key sends, like the button.
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = {
                            val busyNow = if (taskMode) isCreatingTask else isThinking
                            if (input.isNotBlank() && !busyNow) {
                                if (taskMode) onCreateTask(input) else onSendMessage(input)
                            }
                        }),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.weight(1f).testTag("input_secretary_chat")
                    )
                    val busy = if (taskMode) isCreatingTask else isThinking
                    val canSend = input.isNotBlank() && !busy
                    FilledIconButton(
                        onClick = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            if (taskMode) onCreateTask(input) else onSendMessage(input)
                        },
                        enabled = canSend,
                        modifier = Modifier.size(44.dp).testTag("btn_send_secretary_chat")
                    ) {
                        if (busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        else Icon(
                            if (taskMode) Icons.Default.Add else Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (taskMode) "ثبت وظیفه" else stringResource(R.string.secretary_chat_tab_08),
                            modifier = Modifier.size(20.dp)
                        )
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
    modifier: Modifier = Modifier,
    showTime: Boolean = true,
    onSaveAsNote: ((String) -> Unit)? = null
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
                    if (isUser) {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            lineHeight = 22.sp
                        )
                    } else {
                        com.example.ui.components.ChatMarkdownText(
                            text = message.content,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // If assistant drafted a task/meeting to create:
                    message.suggestedTask?.let { task ->
                        Spacer(modifier = Modifier.height(10.dp))
                        DraftedTaskCard(
                            task = task,
                            isSaved = message.isTaskSaved,
                            onSave = { onSaveTask(task) }
                        )
                    }

                    if (showTime || !isUser) {
                        Row(
                            modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isUser) {
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(com.example.util.ChatMarkdown.toPlainText(message.content)))
                                        Toast.makeText(context, "متن در کلیپ‌بورد کپی شد", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.secretary_chat_tab_09),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { context.shareText(com.example.util.ChatMarkdown.toPlainText(message.content), "اشتراک‌گذاری پاسخ") },
                                    modifier = Modifier.size(28.dp).testTag("chat_share_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "اشتراک‌گذاری پاسخ",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (onSaveAsNote != null) {
                                    IconButton(
                                        onClick = { onSaveAsNote(message.content) },
                                        modifier = Modifier.size(28.dp).testTag("chat_save_note_${message.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.NoteAdd,
                                            contentDescription = "ذخیره در یادداشت‌ها",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            if (showTime) {
                                Text(
                                    text = formatTime(message.timestamp),
                                    fontSize = 10.sp,
                                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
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
                    Text(stringResource(R.string.secretary_chat_tab_05), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.secretary_chat_tab_06), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.US)
    return com.example.calendar.PersianText.toPersianDigits(sdf.format(Date(millis)))
}
