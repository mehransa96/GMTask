package com.example.ui.designsystem

import androidx.compose.foundation.layout.Column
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
        Text("نسخهٔ نصب‌شده  ⁦" + PersianText.toPersianDigits(version) + "⁩")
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
    }
}
