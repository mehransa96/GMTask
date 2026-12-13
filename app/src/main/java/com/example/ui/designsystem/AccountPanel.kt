package com.example.ui.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.example.calendar.PersianText

@Composable
fun AccountPanel(
    email: String?, status: String?, busy: Boolean,
    connect: () -> Unit, sync: () -> Unit, disconnect: () -> Unit,
    canConnect: Boolean = true, desktop: Boolean = false
) {
    var confirm by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainer, border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("کارهای گوگل", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() })
            Text(email ?: "اتصال اختیاری به Google Tasks", color = scheme.primary,
                style = MaterialTheme.typography.titleSmall)
            Text("کارهای فهرست پیش‌فرض گوگل وارد برنامه می‌شوند. تغییر عنوان، متن، تاریخ و وضعیت این کارها در هر دو جهت منتقل می‌شود. کارهای دیگر و حذف‌ها منتقل نمی‌شوند.",
                style = MaterialTheme.typography.bodyMedium)
            val schedule = if (desktop) "هنگام اجرای برنامه، تقریباً هر ۳۰ دقیقه بررسی می‌شود." else
                "با اینترنت، اندروید تقریباً هر ۳۰ دقیقه بررسی را زمان‌بندی می‌کند."
            Text("$schedule اگر همگام‌سازی Firebase روشن باشد، کارهای واردشده به آن حساب هم منتقل می‌شوند.",
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!status.isNullOrBlank()) Text(PersianText.toPersianDigits(status),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
            Button(onClick = if (email == null) connect else sync, enabled = !busy && canConnect,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (email == null) "اتصال حساب گوگل" else "همگام‌سازی اکنون")
            }
            if (email != null) {
                TextButton(onClick = connect, enabled = !busy && canConnect) {
                    Text("تأیید دوبارهٔ دسترسی")
                }
                TextButton(onClick = { confirm = true }, enabled = !busy) {
                    Text("قطع اتصال", color = scheme.error)
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("اتصال قطع شود؟") },
        text = { Text("همگام‌سازی متوقف می‌شود و کارها باقی می‌مانند. برای لغو مجوز برنامه، دسترسی GMTask را در حساب گوگل هم حذف کنید.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                disconnect()
            }) { Text("قطع اتصال") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("انصراف") } }
    )
}
