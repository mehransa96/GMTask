package com.example.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import com.example.desktop.data.DesktopRepository
import com.example.desktop.data.DesktopStore
import com.example.desktop.sync.DesktopSyncEngine
import com.example.desktop.sync.FirebaseConfig
import com.example.desktop.ui.AppShell
import com.example.desktop.ui.DesktopTheme
import java.awt.Dimension
import java.awt.image.BufferedImage
import java.io.File
import javax.swing.JOptionPane

fun main() {
    // One running copy per data folder: two windows on the same database would show diverging
    // data and could sync over each other.
    if (!SingleInstance.acquire(defaultDataDir())) {
        JOptionPane.showMessageDialog(null, "GMTask هم‌اکنون باز است؛ پنجره آن را از نوار وظیفه یا آیکون کنار ساعت باز کنید.", "GMTask", JOptionPane.INFORMATION_MESSAGE)
        return
    }
    val store = DesktopStore(File(defaultDataDir(), "gmtask.db"))
    val repository = DesktopRepository(store)
    val sync = DesktopSyncEngine(store, repository)
    applyBundledFirebaseConfig(sync)

    application {
        val scope = rememberCoroutineScope()
        val state = remember { AppState(store, repository, sync, scope) }
        val windowState = rememberWindowState(size = DpSize(1360.dp, 860.dp), position = WindowPosition.PlatformDefault)
        val trayState = rememberTrayState()
        val icon = remember { appIcon() }

        Tray(icon = icon, state = trayState, tooltip = "GMTask", onAction = { windowState.isMinimized = false })
        LaunchedEffect(Unit) {
            Reminders.run(repository) { title, body -> trayState.sendNotification(Notification(title, body, Notification.Type.Info)) }
        }

        Window(
            onCloseRequest = { store.close(); exitApplication() },
            state = windowState,
            title = "GMTask — مدیریت وظایف",
            icon = icon,
            onPreviewKeyEvent = { e ->
                if (e.type != KeyEventType.KeyDown) return@Window false
                when {
                    e.key == Key.F5 || (e.isCtrlPressed && e.key == Key.R) -> { state.syncNow(); true }
                    e.isCtrlPressed && e.key == Key.N -> { if (state.screen != Screen.TASKS && state.screen != Screen.CALENDAR) state.screen = Screen.TASKS; state.newTaskRequests++; true }
                    e.isCtrlPressed && e.key == Key.F -> { state.screen = Screen.TASKS; state.searchRequests++; true }
                    e.isCtrlPressed && e.key in NUMBER_KEYS -> { state.screen = Screen.entries[NUMBER_KEYS.indexOf(e.key)]; true }
                    else -> false
                }
            }
        ) {
            window.minimumSize = Dimension(1024, 680)
            MenuBar {
                Menu("فایل") {
                    Item("وظیفه جدید", shortcut = KeyShortcut(Key.N, ctrl = true)) { state.screen = Screen.TASKS; state.newTaskRequests++ }
                    Item("همگام‌سازی", shortcut = KeyShortcut(Key.F5)) { state.syncNow() }
                    Separator()
                    Item("خروج") { store.close(); exitApplication() }
                }
                Menu("نمایش") {
                    Screen.entries.forEachIndexed { i, s -> Item(s.title, shortcut = KeyShortcut(NUMBER_KEYS[i], ctrl = true)) { state.screen = s } }
                }
            }
            androidx.compose.runtime.key(state.persianDigits) {
                com.example.calendar.PersianText.usePersianDigits = state.persianDigits
                DesktopTheme(state.themePreset, state.themeMode) { AppShell(state) }
            }
        }
    }
}

private val NUMBER_KEYS = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)

/**
 * A build can ship the Firebase project's public config (CI writes firebase-config.json from the
 * same google-services.json the Android release uses), so the desktop app is ready to sign in
 * without manual setup. A config the user entered themselves is never overwritten.
 */
private fun applyBundledFirebaseConfig(sync: DesktopSyncEngine) {
    if (sync.config()?.isComplete == true) return
    val json = Thread.currentThread().contextClassLoader.getResourceAsStream("firebase-config.json")?.use { it.readBytes().decodeToString() } ?: return
    runCatching { FirebaseConfig.fromGoogleServicesJson(json) }.onSuccess { sync.saveConfig(it.apiKey, it.projectId) }
}

/** Tray/window icon: the "GM" badge drawn in code so no binary asset is needed. */
private fun appIcon(): BitmapPainter {
    val size = 64
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    g.color = java.awt.Color(0x1E, 0x40, 0xAF)
    g.fillRoundRect(0, 0, size, size, 18, 18)
    g.color = java.awt.Color.WHITE
    g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 28)
    val fm = g.fontMetrics
    val text = "GM"
    g.drawString(text, (size - fm.stringWidth(text)) / 2, (size - fm.height) / 2 + fm.ascent)
    g.dispose()
    return BitmapPainter(img.toComposeImageBitmap())
}
