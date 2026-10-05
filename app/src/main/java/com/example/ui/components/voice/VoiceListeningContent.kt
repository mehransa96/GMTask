package com.example.ui.components.voice

import com.example.ui.util.rememberReducedMotion
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicNone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin
import androidx.compose.ui.res.stringResource
import com.example.R

/** Microphone, live transcript and the actions available while (or after) listening. */
@Composable
internal fun VoiceListeningContent(
    isListening: Boolean,
    isProcessing: Boolean,
    transcript: String,
    soundLevel: Float,
    onMicClick: () -> Unit,
    onQuickSave: () -> Unit,
    onAnalyze: () -> Unit,
    onUseSystemDialog: () -> Unit
) {
    // Decorative motion stops when the system has animations turned off.
    val reducedMotion = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulseScaleAnimated by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "micScale"
    )
    val pulseScale = if (reducedMotion) 1f else pulseScaleAnimated
    val waveAlphaAnimated by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "waveAlpha"
    )
    val waveAlpha = if (reducedMotion) 0.2f else waveAlphaAnimated
    val micLabel = if (isListening) stringResource(R.string.voice_listening_content_08) else stringResource(R.string.voice_listening_content_09)

    Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(126.dp)
                .scale(if (isListening) (1f + soundLevel / 16f) * pulseScale else 1f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isListening) waveAlpha else 0.08f))
        )
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer)
                .clickable(enabled = !isProcessing, role = Role.Button, onClickLabel = micLabel, onClick = onMicClick)
                .semantics { contentDescription = micLabel }
                .testTag("voice_dialog_mic_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isListening) Icons.Default.Mic else Icons.Default.MicNone,
                contentDescription = null,
                tint = if (isListening) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))
    AudioEqualizer(soundLevel = soundLevel, isListening = isListening, modifier = Modifier.fillMaxWidth(0.6f).height(26.dp))
    Spacer(modifier = Modifier.height(14.dp))

    Text(
        text = when {
            isListening -> stringResource(R.string.voice_listening_content_10)
            isProcessing -> stringResource(R.string.voice_listening_content_11)
            else -> stringResource(R.string.voice_listening_content_12)
        },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )

    Spacer(modifier = Modifier.height(8.dp))

    val hasText = transcript.isNotBlank()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            1.dp,
            if (hasText) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = if (hasText) "«$transcript»" else com.example.calendar.PersianText.toPersianDigits(stringResource(R.string.voice_listening_content_13)),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (hasText) FontWeight.SemiBold else FontWeight.Normal,
            color = if (hasText) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }

    Spacer(modifier = Modifier.height(18.dp))

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasText) {
            Button(
                onClick = onQuickSave,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("btn_quick_save_voice_task")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.voice_listening_content_01), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            OutlinedButton(onClick = onAnalyze, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.voice_listening_content_02), fontSize = 12.sp)
            }
        }
        TextButton(onClick = onUseSystemDialog, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.voice_listening_content_03), fontSize = 12.sp)
        }
    }
}

@Composable
internal fun PermissionRequiredContent(onRequestPermission: () -> Unit, onOpenSettings: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(76.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(stringResource(R.string.voice_listening_content_04), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.voice_listening_content_05),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("grant_mic_permission_btn")
        ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.voice_listening_content_06), fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenSettings, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.voice_listening_content_07), fontSize = 12.sp)
        }
    }
}

/** Seven bars driven by the microphone level. */
@Composable
private fun AudioEqualizer(soundLevel: Float, isListening: Boolean, modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "equalizer")
    val phaseAnimated by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val phase = if (reducedMotion) 0f else phaseAnimated
    val level = (soundLevel / 10f).coerceIn(0f, 1f)
    Row(modifier = modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        repeat(7) { i ->
            val fraction = if (isListening) {
                (0.2f + abs(sin(phase + i * 0.7f)) * 0.35f + level * 0.45f).coerceIn(0.15f, 1f)
            } else {
                0.15f
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
            )
        }
    }
}
