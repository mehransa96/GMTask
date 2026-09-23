package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat

/**
 * Reusable Voice Dictation Launcher for fast voice-to-text input across text fields.
 */
@Composable
fun rememberVoiceDictationLauncher(
    promptFa: String = "وظیفه خود را بیان کنید...",
    onResult: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onResult(spoken.trim())
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            launchSpeechIntent(context, speechLauncher, promptFa)
        } else {
            Toast.makeText(
                context,
                "برای تبدیل گفتار به متن، دسترسی به میکروفون الزامی است",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    return remember(context, promptFa) {
        {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (hasPermission) {
                launchSpeechIntent(context, speechLauncher, promptFa)
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}

private fun launchSpeechIntent(
    context: Context,
    launcher: androidx.activity.result.ActivityResultLauncher<Intent>,
    promptFa: String
) {
    try {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, promptFa)
        }
        launcher.launch(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "سرویس تشخیص گفتار در دسترس نیست", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun VoiceDictationIconButton(
    onSpokenText: (String) -> Unit,
    modifier: Modifier = Modifier,
    promptFa: String = "صحبت کنید...",
    contentDescription: String = "ورود صوتی متن",
    tint: Color = MaterialTheme.colorScheme.primary,
    testTag: String = "btn_voice_dictation"
) {
    val launchVoice = rememberVoiceDictationLauncher(
        promptFa = promptFa,
        onResult = onSpokenText
    )

    IconButton(
        onClick = launchVoice,
        modifier = modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = contentDescription,
            tint = tint
        )
    }
}
