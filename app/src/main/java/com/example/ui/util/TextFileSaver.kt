package com.example.ui.util

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Saves text as a .txt file where the user picks (the system "save as" screen: phone storage,
 * Downloads, Drive …). Returns a function taking the suggested file name and the text; the text
 * is written as UTF-8, whatever its length.
 */
@Composable
fun rememberTextFileSaver(): (fileName: String, text: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Kept in memory only: a long note must not go into the saved-state bundle.
    var pending by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        val text = pending
        pending = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write((if (text.endsWith("\n")) text else text + "\n").toByteArray(Charsets.UTF_8))
                    } ?: error("no stream")
                }.isSuccess
            }
            Toast.makeText(context, if (ok) "فایل متنی ذخیره شد" else "ذخیره فایل انجام نشد", Toast.LENGTH_SHORT).show()
        }
    }
    return remember(launcher) {
        { fileName, text ->
            pending = text
            try {
                launcher.launch(fileName)
            } catch (_: android.content.ActivityNotFoundException) {
                pending = null
                Toast.makeText(context, "برنامه‌ای برای ذخیره فایل پیدا نشد", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
