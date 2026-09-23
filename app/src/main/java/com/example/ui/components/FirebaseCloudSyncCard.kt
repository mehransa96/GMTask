package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.sync.FirebaseSyncManager
import com.example.sync.SyncState
import com.example.sync.SyncStatus
import java.util.Date

@Composable
fun FirebaseCloudSyncCard(
    syncStatus: SyncStatus,
    onSyncNow: () -> Unit,
    onBackupToCloud: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onSetSyncCode: (String) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showConnectDialog by remember { mutableStateOf(false) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var codeCopiedToast by remember { mutableStateOf(false) }

    LaunchedEffect(codeCopiedToast) {
        if (codeCopiedToast) {
            kotlinx.coroutines.delay(2000)
            codeCopiedToast = false
        }
    }

    val rotationTransition = rememberInfiniteTransition(label = "sync_rotation")
    val rotationAngle by rotationTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    val lastSyncFormatted = remember(syncStatus.lastSyncTimestamp) {
        if (syncStatus.lastSyncTimestamp > 0L) {
            try {
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = syncStatus.lastSyncTimestamp }
                val jDate = JalaliCalendar.gregorianToJalali(
                    cal.get(java.util.Calendar.YEAR),
                    cal.get(java.util.Calendar.MONTH) + 1,
                    cal.get(java.util.Calendar.DAY_OF_MONTH)
                )
                val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                val minute = cal.get(java.util.Calendar.MINUTE)
                "${jDate.formatNumeric(false)} ساعت ${String.format("%02d:%02d", hour, minute)}"
            } catch (e: Exception) {
                "به‌تازگی"
            }
        } else {
            "تاکنون همگام‌سازی نشده"
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(
            1.dp,
            when (syncStatus.state) {
                SyncState.SYNCING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                SyncState.SUCCESS -> Color(0xFF10B981).copy(alpha = 0.4f)
                SyncState.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                SyncState.IDLE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("firebase_cloud_sync_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = when (syncStatus.state) {
                                SyncState.SYNCING -> Icons.Default.Sync
                                SyncState.SUCCESS -> Icons.Default.CloudDone
                                SyncState.ERROR -> Icons.Default.CloudOff
                                SyncState.IDLE -> Icons.Default.Cloud
                            },
                            contentDescription = null,
                            tint = when (syncStatus.state) {
                                SyncState.SYNCING -> MaterialTheme.colorScheme.primary
                                SyncState.SUCCESS -> Color(0xFF10B981)
                                SyncState.ERROR -> MaterialTheme.colorScheme.error
                                SyncState.IDLE -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier
                                .size(20.dp)
                                .then(
                                    if (syncStatus.state == SyncState.SYNCING) Modifier.rotate(rotationAngle) else Modifier
                                )
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = "همگام‌سازی ابری فایربیس (چند دستگاهی)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "پشتیبان آنلاین و هماهنگی همزمان",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live status tag
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (syncStatus.state) {
                        SyncState.SYNCING -> MaterialTheme.colorScheme.primaryContainer
                        SyncState.SUCCESS -> Color(0xFFD1FAE5)
                        SyncState.ERROR -> MaterialTheme.colorScheme.errorContainer
                        SyncState.IDLE -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = when (syncStatus.state) {
                            SyncState.SYNCING -> "در حال هماهنگی..."
                            SyncState.SUCCESS -> "متصل و به‌روز"
                            SyncState.ERROR -> "خطا در اتصال"
                            SyncState.IDLE -> "آماده اتصال"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (syncStatus.state) {
                            SyncState.SYNCING -> MaterialTheme.colorScheme.onPrimaryContainer
                            SyncState.SUCCESS -> Color(0xFF065F46)
                            SyncState.ERROR -> MaterialTheme.colorScheme.onErrorContainer
                            SyncState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Explanation
            Text(
                text = "با سیستم همگام‌سازی ابری Firestore، وظایف و یادداشت‌های شما بصورت امن در سرور پشتیبان‌گیری شده و با ورود همین کد همگام‌سازی در سایر گوشی‌ها یا تبلت‌هایتان، بصورت آنی هماهنگ می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Sync Code Container
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "شناسه همگام‌سازی شما (Sync Code):",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = syncStatus.syncCode.ifBlank { "---" },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Sync Code", syncStatus.syncCode)
                                clipboard.setPrimaryClip(clip)
                                codeCopiedToast = true
                            },
                            modifier = Modifier.size(36.dp).testTag("copy_sync_code_button")
                        ) {
                            Icon(
                                imageVector = if (codeCopiedToast) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "کپی شناسه همگام‌سازی",
                                tint = if (codeCopiedToast) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledTonalButton(
                            onClick = { showConnectDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(36.dp).testTag("link_device_button")
                        ) {
                            Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("اتصال به دستگاه دیگر", fontSize = 11.5.sp)
                        }
                    }
                }
            }

            AnimatedVisibility(visible = codeCopiedToast) {
                Text(
                    text = "✓ کد همگام‌سازی در کلیپ‌بورد کپی شد",
                    color = Color(0xFF10B981),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Realtime Auto-Sync Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "همگام‌سازی زنده و خودکار (Realtime)",
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "به‌روزرسانی آنی تغییرات هنگام افزودن یا انجام وظایف",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = syncStatus.isAutoSyncActive,
                    onCheckedChange = { onToggleAutoSync(it) },
                    modifier = Modifier.testTag("auto_sync_toggle")
                )
            }

            // Last Sync info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "آخرین همگام‌سازی: $lastSyncFormatted",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (syncStatus.message.isNotBlank() && syncStatus.state != SyncState.IDLE) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = syncStatus.message,
                    fontSize = 11.5.sp,
                    color = when (syncStatus.state) {
                        SyncState.ERROR -> MaterialTheme.colorScheme.error
                        SyncState.SUCCESS -> Color(0xFF059669)
                        else -> MaterialTheme.colorScheme.primary
                    },
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onSyncNow,
                    enabled = syncStatus.state != SyncState.SYNCING,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("sync_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .then(
                                if (syncStatus.state == SyncState.SYNCING) Modifier.rotate(rotationAngle) else Modifier
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (syncStatus.state == SyncState.SYNCING) "در حال اتصال..." else "همگام‌سازی اکنون",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                FilledTonalButton(
                    onClick = onBackupToCloud,
                    enabled = syncStatus.state != SyncState.SYNCING,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("backup_to_cloud_button")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("پشتیبان ابری", fontSize = 11.5.sp)
                }

                OutlinedButton(
                    onClick = { showRestoreConfirmDialog = true },
                    enabled = syncStatus.state != SyncState.SYNCING,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("restore_from_cloud_button")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("بازیابی", fontSize = 11.5.sp)
                }
            }
        }
    }

    // Connect to Another Device Dialog
    if (showConnectDialog) {
        var inputCode by remember { mutableStateOf("") }
        var inputError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showConnectDialog = false },
            icon = { Icon(Icons.Default.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("اتصال به دستگاه دیگر", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "کد همگام‌سازی نمایش‌داده‌شده در دستگاه دیگر (گوشی، تبلت و ...) را وارد کنید تا تمامی کارهای شما یکپارچه و مشترک شوند:",
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = inputCode,
                        onValueChange = {
                            inputCode = it.uppercase()
                            inputError = false
                        },
                        label = { Text("کد همگام‌سازی (مانند SYNC-XXXXXX)") },
                        singleLine = true,
                        isError = inputError,
                        supportingText = if (inputError) {
                            { Text("لطفاً یک کد معتبر وارد نمایید") }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("connect_sync_code_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "نکته: با اتصال به این کد، تغییرات بعدی روی هر دو دستگاه بصورت همزمان منعکس خواهد شد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = inputCode.trim()
                        if (clean.length >= 4) {
                            onSetSyncCode(clean)
                            showConnectDialog = false
                        } else {
                            inputError = true
                        }
                    },
                    modifier = Modifier.testTag("confirm_connect_sync_button")
                ) {
                    Text("اتصال و همگام‌سازی")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConnectDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    // Restore from Cloud Confirmation Dialog
    if (showRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmDialog = false },
            icon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("بازیابی اطلاعات از فضای ابری", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "با تایید این عملیات، تمامی وظایف و یادداشت‌های ذخیره‌شده در فضای ابری فایربیس دریافت شده و با اطلاعات جاری دستگاه ادغام خواهند شد. آیا ادامه می‌دهید؟",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreConfirmDialog = false
                        onRestoreFromCloud()
                    },
                    modifier = Modifier.testTag("confirm_cloud_restore_button")
                ) {
                    Text("شروع بازیابی")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}
