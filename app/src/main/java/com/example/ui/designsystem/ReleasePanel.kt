package com.example.ui.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalUriHandler
import com.example.calendar.PersianText
import com.example.util.ReleaseCheck
import kotlinx.coroutines.*

@Composable
fun ReleasePanel(version: String, windows: Boolean) {
    val scope = rememberCoroutineScope()
    val browser = LocalUriHandler.current
    var checking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<String?>(null) }
    Column {
        Text("نسخهٔ نصب‌شده  \u2066" + PersianText.toPersianDigits(version) + "\u2069")
        OutlinedButton(enabled = !checking, onClick = {
            checking = true
            message = ""
            update = null
            scope.launch {
                try {
                    update = withContext(Dispatchers.IO) { ReleaseCheck.latest(version, windows) }
                    if (update == null) message = "نسخهٔ جدیدتری برای این دستگاه پیدا نشد."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    message = "بررسی نسخه ممکن نشد. اتصال اینترنت را بررسی کنید و دوباره تلاش کنید."
                } finally {
                    checking = false
                }
            }
        }) { Text(if (checking) "در حال بررسی…" else "بررسی به‌روزرسانی در گیت‌هاب") }
        update?.let { tag ->
            Button(onClick = {
                try {
                    browser.openUri("https://github.com/mehransa96/GMTask/releases/tag/$tag")
                } catch (_: Exception) {
                    message = "باز کردن مرورگر ممکن نشد."
                }
            }) { Text("مشاهدهٔ نسخهٔ " + PersianText.toPersianDigits(tag.drop(1))) }
        }
        if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodySmall)
        LicensePanel(windows)
    }
}

private object Notices {
    fun read(name: String): List<String> =
        Notices::class.java.getResourceAsStream("/$name.txt")?.bufferedReader()?.use { it.readLines() }
            ?: listOf("دسترسی به فایل مجوز ممکن نشد.")
}

@Composable
private fun LicensePanel(windows: Boolean) {
    var show by remember { mutableStateOf(false) }
    TextButton(onClick = { show = !show }) {
        Text(if (show) "بستن مجوزها" else "مجوزهای نرم‌افزار")
    }
    if (!show) return
    val lines by produceState(emptyList<String>(), windows) {
        value = withContext(Dispatchers.IO) {
            val platform = if (windows) "Windows" else "Android"
            listOf("GMTask-$platform", "Vazirmatn-OFL", "Glisse-MIT", "Apache-2.0")
                .flatMap { listOf(it, "") + Notices.read(it) + "" }
        }
    }
    // Keep the notices in the existing settings window. A second native surface
    // stalled Android 9 software rendering when opening the former dialog.
    Text("کتابخانه‌ها و مجوزها", style = MaterialTheme.typography.titleSmall)
    LazyColumn(Modifier.heightIn(max = 340.dp)) {
        items(lines) { line ->
            Text(line, style = MaterialTheme.typography.bodySmall)
        }
    }
}
