package com.example.desktop.ui

import com.example.ui.theme.surfaceDepth
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.desktop.AppState
import com.example.ui.theme.LocalGlassStyle
import com.example.ui.theme.glassBackdrop
import com.example.desktop.Screen
import com.example.desktop.sync.DesktopSyncStatus
import com.example.desktop.sync.SyncPhase
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun AppShell(state: AppState, modifier: Modifier = Modifier) {
    // Liquid Glass presets paint their backdrop under the (then clear) page.
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize().glassBackdrop(LocalGlassStyle.current)) {
        Row(Modifier.fillMaxSize()) {
            SideRail(state)
            if (!LocalGlassStyle.current.family.hasDepth) VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.weight(1f).fillMaxHeight()) {
                androidx.compose.animation.AnimatedContent(
                    targetState = state.screen,
                    transitionSpec = { fadeThrough() },
                    label = "screen",
                    modifier = Modifier.fillMaxSize()
                ) { screen ->
                    when (screen) {
                        Screen.TASKS -> TasksScreen(state)
                        Screen.CALENDAR -> CalendarScreen(state)
                        Screen.NOTES -> NotesScreen(state)
                        Screen.REPORTS -> ReportsScreen(state)
                        Screen.DASTYAR -> DastyarScreen(state)
                        Screen.SETTINGS -> SettingsScreen(state)
                    }
                }
                SnackbarHost(state.snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
            }
        }
    }
}

@Composable
private fun SideRail(state: AppState) {
    val style = LocalGlassStyle.current
    val shape = style.panelShape(18.dp)
    val rail = if (style.family.hasDepth) {
        Modifier.width(108.dp).padding(horizontal = 6.dp, vertical = 10.dp)
            .surfaceDepth(style, shape, emphasized = true)
            .clip(shape)
            .then(style.rim?.let { Modifier.border(it, shape) } ?: Modifier)
    } else Modifier.width(96.dp)
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = rail,
        header = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 16.dp, bottom = 20.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                ) {
                    Text("GM", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text("GMTask", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    ) {
        Screen.entries.forEachIndexed { index, s ->
            TooltipArea(tooltip = { Tooltip("${s.title}  (Ctrl+${index + 1})") }) {
                NavigationRailItem(
                    // On Liquid Glass, unselected icons use the theme's inactive opacity.
                    colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                        unselectedIconColor = LocalGlassStyle.current.inactiveIcon(MaterialTheme.colorScheme.onSurfaceVariant)
                    ),
                    selected = state.screen == s,
                    onClick = { state.screen = s },
                    icon = { Icon(s.icon, contentDescription = null) },
                    label = { Text(s.title, maxLines = 1) },
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.weight(1f))
        SyncButton(state)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun Tooltip(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 4.dp) {
        Text(text, color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

fun syncStatusLine(s: DesktopSyncStatus): String = when {
    !s.configured -> "همگام‌سازی ابری تنظیم نشده است"
    s.accountEmail == null -> "وارد حساب نشده‌اید"
    s.phase == SyncPhase.SYNCING -> "در حال همگام‌سازی…"
    s.phase == SyncPhase.ERROR -> s.message
    s.lastSyncMillis > 0 -> "آخرین همگام‌سازی: " + fa(SimpleDateFormat("HH:mm").format(Date(s.lastSyncMillis)))
    else -> "هنوز همگام‌سازی نشده است"
}

/** The Sync button (also F5 / Ctrl+R): one round of upload + download with the cloud. */
@Composable
private fun SyncButton(state: AppState) {
    val status by state.sync.status.collectAsState()
    val syncing = status.phase == SyncPhase.SYNCING
    val angle by rememberInfiniteTransition(label = "sync").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "syncAngle"
    )
    val ready = status.configured && status.accountEmail != null
    val (icon, tint) = when {
        !ready -> Icons.Outlined.CloudOff to MaterialTheme.colorScheme.onSurfaceVariant
        syncing -> Icons.Outlined.Sync to MaterialTheme.colorScheme.primary
        status.phase == SyncPhase.ERROR -> Icons.Outlined.ErrorOutline to MaterialTheme.colorScheme.error
        status.phase == SyncPhase.SUCCESS -> Icons.Outlined.CloudDone to MaterialTheme.colorScheme.primary
        else -> Icons.Outlined.CloudSync to MaterialTheme.colorScheme.primary
    }
    TooltipArea(tooltip = { Tooltip(syncStatusLine(status) + "  (F5)") }) {
        NavigationRailItem(
            selected = false,
            enabled = !syncing,
            onClick = { if (ready) state.syncNow() else state.screen = Screen.SETTINGS },
            icon = { Icon(icon, contentDescription = null, tint = tint, modifier = if (syncing) Modifier.rotate(angle) else Modifier) },
            label = { Text("همگام‌سازی", maxLines = 1, textAlign = TextAlign.Center) }
        )
    }
}
