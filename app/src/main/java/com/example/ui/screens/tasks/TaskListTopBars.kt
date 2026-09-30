package com.example.ui.screens.tasks

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import com.example.ui.theme.AppTheme
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ChecklistRtl
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.sync.SyncState
import com.example.ui.components.GMTaskBrandHeader
import com.example.ui.theme.LowEmerald
import androidx.compose.ui.res.stringResource
import com.example.R

/** Top bar shown while tasks are multi-selected. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionTopBar(
    selectedCount: Int,
    isAllSelected: Boolean,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onCompleteSelected: () -> Unit,
    onMarkSelectedPending: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClearSelection, modifier = Modifier.testTag("btn_close_selection")) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.task_list_top_bars_02))
            }
        },
        title = {
            Text(
                text = stringResource(R.string.task_list_top_bars_03, selectedCount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        actions = {
            IconButton(onClick = onToggleSelectAll, modifier = Modifier.testTag("btn_select_all")) {
                Icon(
                    imageVector = if (isAllSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                    contentDescription = if (isAllSelected) stringResource(R.string.task_list_top_bars_10) else stringResource(R.string.task_list_top_bars_11)
                )
            }
            IconButton(onClick = onCompleteSelected, modifier = Modifier.testTag("btn_batch_complete")) {
                Icon(Icons.Default.DoneAll, contentDescription = stringResource(R.string.task_list_top_bars_04), tint = LowEmerald)
            }
            IconButton(onClick = onMarkSelectedPending, modifier = Modifier.testTag("btn_batch_pending")) {
                Icon(Icons.Default.RemoveDone, contentDescription = stringResource(R.string.task_list_top_bars_05))
            }
            IconButton(onClick = onDeleteSelected, modifier = Modifier.testTag("btn_batch_delete")) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.task_list_top_bars_06),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

/** Regular top bar: focus toggle, date/brand header and quick actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskListTopBar(
    today: JalaliDate,
    isFocusMode: Boolean,
    isTwoColumn: Boolean,
    isMinimalMode: Boolean,
    /** null when cloud sync is not available or the user is signed out. */
    syncState: SyncState?,
    onToggleFocusMode: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleColumns: () -> Unit,
    onToggleMinimalMode: () -> Unit,
    onOpenTaskCrudManager: (() -> Unit)?,
    onOpenSettings: () -> Unit
) {
    CenterAlignedTopAppBar(
        navigationIcon = {
            TopBarIconButton(
                icon = if (isFocusMode) Icons.Default.FilterCenterFocus else Icons.Outlined.CenterFocusWeak,
                contentDescription = if (isFocusMode) stringResource(R.string.task_list_top_bars_12) else stringResource(R.string.task_list_top_bars_13),
                onClick = onToggleFocusMode,
                highlighted = isFocusMode,
                strongHighlight = true,
                iconSize = 22,
                modifier = Modifier.padding(start = 8.dp).testTag("btn_focus_mode_toggle")
            )
        },
        title = {
            if (isFocusMode) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.focus_mode_banner_01),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.task_list_top_bars_01),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }
            } else {
                // Keyed on the date so the holiday badge also rolls over at midnight.
                val holiday = remember(today) { PersianHolidays.getHoliday(today.year, today.month, today.day) }
                val isFriday = remember(today) { PersianHolidays.isFriday(today.year, today.month, today.day) }
                GMTaskBrandHeader(
                    subtitle = today.formatDetailed(),
                    holidayTitle = holiday?.title,
                    isFriday = isFriday,
                    onBrandClick = onOpenSettings
                )
            }
        },
        actions = {
            SyncButton(syncState = syncState, onSyncNow = onSyncNow, onOpenSettings = onOpenSettings)
            // Layout toggles and the task manager live in a menu so the title has room on phones
            // (with five buttons the brand header wrapped and the date was cut off).
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                TopBarIconButton(
                    icon = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.task_list_more_options),
                    onClick = { menuOpen = true },
                    tintNeutral = true,
                    modifier = Modifier.testTag("btn_task_list_more")
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isTwoColumn) stringResource(R.string.task_list_top_bars_14) else stringResource(R.string.task_list_top_bars_15)) },
                        leadingIcon = { Icon(if (isTwoColumn) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView, contentDescription = null) },
                        onClick = { menuOpen = false; onToggleColumns() },
                        modifier = Modifier.testTag("btn_toggle_column_layout")
                    )
                    DropdownMenuItem(
                        text = { Text(if (isMinimalMode) stringResource(R.string.task_list_top_bars_16) else stringResource(R.string.task_list_top_bars_17)) },
                        leadingIcon = { Icon(if (isMinimalMode) Icons.Default.FormatListBulleted else Icons.Outlined.Checklist, contentDescription = null) },
                        trailingIcon = if (isMinimalMode) {
                            { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = { menuOpen = false; onToggleMinimalMode() },
                        modifier = Modifier.testTag("btn_toggle_minimal_mode")
                    )
                    if (onOpenTaskCrudManager != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.task_list_top_bars_07)) },
                            leadingIcon = { Icon(Icons.Outlined.ChecklistRtl, contentDescription = null) },
                            onClick = { menuOpen = false; onOpenTaskCrudManager() },
                            modifier = Modifier.testTag("btn_open_crud_manager")
                        )
                    }
                }
            }
            TopBarIconButton(
                icon = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.task_list_top_bars_08),
                onClick = onOpenSettings,
                tintNeutral = true,
                modifier = Modifier.padding(end = 8.dp).testTag("btn_open_settings")
            )
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = if (isFocusMode) Color.Transparent else MaterialTheme.colorScheme.background
        )
    )
}

/**
 * Rounded-square icon button used across the task top bar. [highlighted] marks an active
 * toggle; [strongHighlight] fills it with the primary colour (used for focus mode).
 */
@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    strongHighlight: Boolean = false,
    tintNeutral: Boolean = false,
    iconSize: Int = 20
) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        highlighted && strongHighlight -> colors.primary
        highlighted -> colors.primaryContainer
        else -> colors.surfaceVariant.copy(alpha = 0.7f)
    }
    val tint = when {
        highlighted && strongHighlight -> colors.onPrimary
        highlighted -> colors.primary
        tintNeutral -> colors.onSurfaceVariant
        else -> colors.primary
    }
    IconButton(onClick = onClick, modifier = modifier) {
        Surface(shape = RoundedCornerShape(12.dp), color = container, modifier = Modifier.size(40.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize.dp))
            }
        }
    }
}

@Composable
private fun SyncButton(syncState: SyncState?, onSyncNow: () -> Unit, onOpenSettings: () -> Unit) {
    val isSyncing = syncState == SyncState.SYNCING
    val spin by rememberInfiniteTransition(label = "sync_spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "sync_angle"
    )
    val colors = MaterialTheme.colorScheme
    val (container, tint, icon) = when (syncState) {
        null -> Triple(colors.surfaceVariant.copy(alpha = 0.5f), colors.onSurfaceVariant.copy(alpha = 0.7f), Icons.Default.CloudOff)
        SyncState.SYNCING -> Triple(colors.primaryContainer.copy(alpha = 0.8f), colors.primary, Icons.Default.Sync)
        SyncState.SUCCESS -> Triple(AppTheme.status.successContainer, AppTheme.status.success, Icons.Default.CloudDone)
        SyncState.ERROR -> Triple(colors.errorContainer.copy(alpha = 0.8f), colors.error, Icons.Default.CloudOff)
        SyncState.IDLE -> Triple(colors.surfaceVariant.copy(alpha = 0.7f), colors.primary, Icons.Default.CloudSync)
    }
    IconButton(onClick = if (syncState == null) onOpenSettings else onSyncNow, enabled = !isSyncing, modifier = Modifier.testTag("btn_quick_cloud_sync")) {
        Surface(shape = RoundedCornerShape(12.dp), color = container, modifier = Modifier.size(40.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (syncState == null) "همگام‌سازی ابری فعال نیست؛ تنظیمات" else stringResource(R.string.task_list_top_bars_09),
                    tint = tint,
                    modifier = Modifier.size(20.dp).then(if (isSyncing) Modifier.rotate(spin) else Modifier)
                )
            }
        }
    }
}

/** Soft blurred glow + scrim behind the list while focus mode is on. */
@Composable
internal fun FocusModeBackdrop() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .blur(36.dp)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    radius = 900f
                )
            )
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.White.copy(alpha = 0.45f)
                else Color.Black.copy(alpha = 0.40f)
            )
    )
}
