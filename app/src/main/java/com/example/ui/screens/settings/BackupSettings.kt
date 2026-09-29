package com.example.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.util.pressScaleEffect

@Composable
internal fun BackupSettingsSection(onExport: () -> Unit, onImport: () -> Unit) {
    SettingsSection(title = "پشتیبان‌گیری و بازیابی محلی") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("مدیریت نسخه پشتیبان (JSON)", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "می‌توانید از تمام وظایف خود فایل پشتیبان بگیرید تا در مکانی امن نگه دارید یا در صورت تعویض دستگاه، دوباره آن‌ها را بازیابی کنید.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onExport, modifier = Modifier.weight(1f).pressScaleEffect(0.95f)) {
                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("خروجی JSON", fontSize = 13.sp)
            }
            Button(onClick = onImport, modifier = Modifier.weight(1f).pressScaleEffect(0.95f)) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("بازیابی اطلاعات", fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun DialogOptionButton(icon: ImageVector, text: String, onClick: () -> Unit, primary: Boolean = false) {
    val content: @Composable () -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text)
    }
    if (primary) {
        Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) { content() }
    } else {
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
internal fun ExportOptionsDialog(
    onSaveToFile: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.FileDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("خروجی نسخه پشتیبان") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("نسخه پشتیبان از تمام وظایف آماده شد. روش ذخیره یا ارسال را انتخاب کنید:", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                DialogOptionButton(Icons.Default.Save, "ذخیره در حافظه دستگاه", onSaveToFile)
                DialogOptionButton(Icons.Default.Share, "اشتراک‌گذاری (تلگرام، درایو، ایمیل…)", onShare)
                DialogOptionButton(Icons.Default.ContentCopy, "کپی متن پشتیبان", onCopy)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}

@Composable
internal fun ImportChoiceDialog(onPickFile: () -> Unit, onPasteText: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.FileUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("بازیابی اطلاعات از فایل پشتیبان") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("نحوه بازیابی اطلاعات را انتخاب کنید:", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                DialogOptionButton(Icons.Default.FolderOpen, "انتخاب فایل پشتیبان از حافظه", onPickFile, primary = true)
                DialogOptionButton(Icons.Default.ContentPaste, "الصاق مستقیم متن پشتیبان", onPasteText)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
internal fun PasteImportDialog(
    text: String,
    onTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الصاق متن پشتیبان") },
        text = {
            Column {
                Text(
                    text = "متن پشتیبان را در کادر زیر قرار دهید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 240.dp),
                    placeholder = { Text("{\"version\": 3, \"tasks\": [...]}") }
                )
            }
        },
        confirmButton = { Button(onClick = onConfirm, enabled = text.isNotBlank()) { Text("بررسی و تایید") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** Last step: merge into current tasks, or replace them (destructive, shown in error colour). */
@Composable
internal fun ImportStrategyDialog(
    taskCount: Int,
    noteCount: Int,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("تایید بازیابی اطلاعات") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val found = if (noteCount > 0) "$taskCount وظیفه و $noteCount یادداشت" else "$taskCount وظیفه"
                Text(
                    com.example.calendar.PersianText.toPersianDigits("$found در فایل پشتیبان شناسایی شد."),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    "وظایفی که از قبل وجود دارند به‌روز می‌شوند و تکراری ساخته نمی‌شوند. مایلید اطلاعات چگونه وارد شوند؟",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                DialogOptionButton(Icons.Default.Add, "ادغام با وظایف فعلی", onMerge, primary = true)
                OutlinedButton(
                    onClick = onReplace,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (noteCount > 0) "جایگزینی کامل (حذف وظایف و یادداشت‌های فعلی)" else "جایگزینی کامل (حذف وظایف فعلی)")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
