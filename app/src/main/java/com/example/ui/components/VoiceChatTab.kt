package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiErrors
import com.example.ai.ChatTurns
import com.example.ui.AssistantViewModel
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Voice conversation with the assistant.
 *
 * What it really does, and says it does: speech is recognised by the system speech recognizer,
 * the reply comes from the AI provider configured in settings, and the reply is read aloud with
 * the system TextToSpeech when a Persian voice is installed. The previous "Live" tab animated a
 * microphone that never listened and sent text to a native-audio model through a text-only call.
 * The conversation is kept in memory only and is gone when the tab closes.
 */
@Composable
fun VoiceChatTab(
    assistantViewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var turns by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var isThinking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var readAloud by remember { mutableStateOf(true) }

    // null = still initialising, false = no Persian voice on this device.
    var ttsReady by remember { mutableStateOf<Boolean?>(null) }
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { initStatus ->
            val result = if (initStatus == TextToSpeech.SUCCESS) engine?.setLanguage(Locale("fa", "IR")) else null
            ttsReady = result != null &&
                result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose { tts.stop(); tts.shutdown() }
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || isThinking) return
        val history = turns
        turns = turns + (ChatTurns.USER to clean)
        input = ""
        isThinking = true
        status = null
        assistantViewModel.voiceChatReply(clean, history) { result ->
            isThinking = false
            result.onSuccess { reply ->
                turns = turns + (ChatTurns.ASSISTANT to reply)
                if (readAloud && ttsReady == true) tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "gmtask-voice-reply")
            }.onFailure { status = AiErrors.userMessage(it) }
        }
    }

    val recognizer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrBlank()) send(spoken)
    }

    fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "سؤال خود را بگویید…")
        }
        try {
            recognizer.launch(intent)
        } catch (e: ActivityNotFoundException) {
            status = "تشخیص گفتار روی این دستگاه در دسترس نیست؛ سؤال را بنویسید."
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.voice_chat_tab_01), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.voice_chat_tab_02),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = readAloud, onCheckedChange = { readAloud = it }, enabled = ttsReady == true)
            Spacer(Modifier.width(8.dp))
            Text(
                when (ttsReady) {
                    false -> stringResource(R.string.voice_chat_tab_06)
                    else -> stringResource(R.string.voice_chat_tab_07)
                },
                style = MaterialTheme.typography.bodySmall
            )
        }

        turns.forEach { (role, text) ->
            val mine = role == ChatTurns.USER
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        if (mine) stringResource(R.string.voice_chat_tab_08) else stringResource(R.string.voice_chat_tab_09),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (isThinking) LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledIconButton(
                onClick = ::startListening,
                enabled = !isThinking,
                shape = CircleShape,
                modifier = Modifier.size(52.dp).testTag("voice_chat_mic_button")
            ) {
                Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.voice_chat_tab_04))
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(stringResource(R.string.voice_chat_tab_03)) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("voice_chat_text_input")
            )
            IconButton(
                onClick = { send(input) },
                enabled = !isThinking && input.isNotBlank(),
                modifier = Modifier.testTag("voice_chat_send_button")
            ) {
                Icon(Icons.Default.Send, contentDescription = stringResource(R.string.voice_chat_tab_05))
            }
        }
    }
}
