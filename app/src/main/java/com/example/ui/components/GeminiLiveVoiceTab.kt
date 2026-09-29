package com.example.ui.components

import com.example.ui.util.rememberReducedMotion
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.UniversalAiClient
import kotlinx.coroutines.launch

@Composable
fun GeminiLiveVoiceTab(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isLiveActive by remember { mutableStateOf(false) }
    var userPromptText by remember { mutableStateOf("") }
    var conversationLog by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var isThinking by remember { mutableStateOf(false) }

    // Decorative motion stops when the system has animations turned off.

    val reducedMotion = rememberReducedMotion()

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScaleAnimated by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseScale = if (reducedMotion) 1f else pulseScaleAnimated

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "گفتگوی صوتی تعاملی (Gemini 2.5 Live Voice)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "تجربه مکالمه صوتی زنده و مستقیم با هوش مصنوعی؛ بدون نیاز به تایپ، ایده‌های خود را بگویید و پاسخ صوتی صمیمی دریافت کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Live Mic Indicator
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(120.dp)
        ) {
            if (isLiveActive) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .scale(pulseScale)
                        .background(
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
                            CircleShape
                        )
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isLiveActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant,
                shadowElevation = 6.dp,
                modifier = Modifier.size(80.dp)
            ) {
                IconButton(
                    onClick = {
                        isLiveActive = !isLiveActive
                    },
                    modifier = Modifier.testTag("toggle_live_mic_button")
                ) {
                    Icon(
                        imageVector = if (isLiveActive) Icons.Default.Mic else Icons.Default.MicNone,
                        contentDescription = "میکروفون زنده",
                        tint = if (isLiveActive) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (isLiveActive) "میکروفون زنده فعال است... بگویید!" else "برای شروع مکالمه زنده، روی میکروفون بزنید",
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = if (isLiveActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = userPromptText,
            onValueChange = { userPromptText = it },
            label = { Text("متن صحبت صوتی یا سوال زنده") },
            placeholder = { Text("مثلاً: سلام! برای امروزم چه پیشنهادی داری؟") },
            modifier = Modifier.fillMaxWidth().testTag("live_voice_text_input"),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                if (userPromptText.isNotBlank()) {
                    val userText = userPromptText.trim()
                    userPromptText = ""
                    conversationLog = conversationLog + Pair("شما", userText)
                    isThinking = true

                    coroutineScope.launch {
                        val res = UniversalAiClient.liveVoiceConversation(userText)
                        isThinking = false
                        res.fold(
                            onSuccess = { reply ->
                                conversationLog = conversationLog + Pair("GMTask Live Voice", reply)
                            },
                            onFailure = { err ->
                                conversationLog = conversationLog + Pair("خطا", com.example.ai.AiErrors.userMessage(err))
                            }
                        )
                    }
                }
            },
            enabled = !isThinking && userPromptText.isNotBlank(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).testTag("send_live_voice_prompt_button")
        ) {
            if (isThinking) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("در حال پردازش صوتی Live...")
            } else {
                Icon(Icons.Default.VolumeUp, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("ارسال به Live Voice API")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (conversationLog.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("تاریخچه مکالمه صوتی زنده:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    conversationLog.forEach { (sender, text) ->
                        Text(
                            text = "**$sender**: $text",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 4.dp),
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}
