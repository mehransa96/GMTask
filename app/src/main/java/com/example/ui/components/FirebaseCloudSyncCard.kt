package com.example.ui.components

import com.example.ui.theme.AppTheme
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
import com.example.sync.SyncState
import com.example.sync.SyncStatus
import java.util.Date
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
fun FirebaseCloudSyncCard(
    syncStatus: SyncStatus,
    onSyncNow: () -> Unit,
    onBackupToCloud: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }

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
                SyncState.SUCCESS -> AppTheme.status.success.copy(alpha = 0.4f)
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
                                SyncState.SUCCESS -> AppTheme.status.success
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
                            text = stringResource(R.string.firebase_cloud_sync_card_01),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.firebase_cloud_sync_card_02),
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
                        SyncState.SUCCESS -> AppTheme.status.successContainer
                        SyncState.ERROR -> MaterialTheme.colorScheme.errorContainer
                        SyncState.IDLE -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = when (syncStatus.state) {
                            SyncState.SYNCING -> stringResource(R.string.firebase_cloud_sync_card_13)
                            SyncState.SUCCESS -> stringResource(R.string.firebase_cloud_sync_card_14)
                            SyncState.ERROR -> stringResource(R.string.firebase_cloud_sync_card_15)
                            SyncState.IDLE -> stringResource(R.string.firebase_cloud_sync_card_16)
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (syncStatus.state) {
                            SyncState.SYNCING -> MaterialTheme.colorScheme.onPrimaryContainer
                            SyncState.SUCCESS -> AppTheme.status.onSuccessContainer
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
                text = stringResource(R.string.firebase_cloud_sync_card_03),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Account the data is synced to
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (syncStatus.isSignedIn) Icons.Default.AccountCircle else Icons.Default.NoAccounts,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.firebase_cloud_sync_card_04),
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                !syncStatus.isCloudAvailable -> stringResource(R.string.firebase_cloud_sync_card_17)
                                syncStatus.isSignedIn -> syncStatus.accountLabel.ifBlank { "حساب فعال" }
                                else -> stringResource(R.string.firebase_cloud_sync_card_18)
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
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
                        text = stringResource(R.string.firebase_cloud_sync_card_05),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = stringResource(R.string.firebase_cloud_sync_card_06),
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
                    text = stringResource(R.string.firebase_cloud_sync_card_12, lastSyncFormatted),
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
                        SyncState.SUCCESS -> AppTheme.status.success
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
                    enabled = syncStatus.isSignedIn && syncStatus.state != SyncState.SYNCING,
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
                        text = if (syncStatus.state == SyncState.SYNCING) stringResource(R.string.firebase_cloud_sync_card_19) else stringResource(R.string.firebase_cloud_sync_card_20),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                FilledTonalButton(
                    onClick = onBackupToCloud,
                    enabled = syncStatus.isSignedIn && syncStatus.state != SyncState.SYNCING,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("backup_to_cloud_button")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.firebase_cloud_sync_card_07), fontSize = 11.5.sp)
                }

                OutlinedButton(
                    onClick = { showRestoreConfirmDialog = true },
                    enabled = syncStatus.isSignedIn && syncStatus.state != SyncState.SYNCING,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("restore_from_cloud_button")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.firebase_cloud_sync_card_08), fontSize = 11.5.sp)
                }
            }
        }
    }

    // Restore from Cloud Confirmation Dialog
    if (showRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmDialog = false },
            icon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.firebase_cloud_sync_card_09), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = stringResource(R.string.firebase_cloud_sync_card_10),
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
                    Text(stringResource(R.string.firebase_cloud_sync_card_11))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmDialog = false }) {
                    Text(stringResource(R.string.add_task_bottom_sheet_18))
                }
            }
        )
    }
}
