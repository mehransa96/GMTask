package com.example.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

fun main(args: Array<String>) {
    val argFiles = LaunchInbox.filesFromArgs(args)
    // One running copy per data folder: two windows on the same database would show diverging
    // data and could sync over each other. A second launch (Explorer's «ارسال به فایل‌باز», or
    // opening GMTask again) hands its files to the running copy, which comes to the front.
    if (!SingleInstance.acquire(defaultDataDir())) {
        val handed = runCatching { LaunchInbox.send(defaultDataDir(), argFiles) }.isSuccess
        if (!handed) JOptionPane.showMessageDialog(null, "GMTask هم‌اکنون باز است؛ پنجره آن را از نوار وظیفه یا آیکون کنار ساعت باز کنید.", "GMTask", JOptionPane.INFORMATION_MESSAGE)
        return
    }
    // Explorer starts one copy per selected file: the others may already have left their files.
    val launchFiles = (argFiles + (runCatching { LaunchInbox.drain(defaultDataDir()).files }.getOrNull() ?: emptyList())).distinctBy { it.absolutePath }
    val store = DesktopStore(File(defaultDataDir(), "gmtask.db"))
    val repository = DesktopRepository(store)
    val sync = DesktopSyncEngine(store, repository)
    applyBundledFirebaseConfig(sync)

    application {
        val scope = rememberCoroutineScope()
        val state = remember { AppState(store, repository, sync, scope) }
        // CI uses an isolated data directory. Report actual Compose layout even if the runner
        // does not expose its window title to PowerShell.
        val qaReady = remember { AtomicBoolean(false) }
        val qaLayout = if (System.getenv("GMTASK_QA_STARTUP_CHECK") == "1") {
            Modifier.onGloballyPositioned { layout ->
                if (layout.size.width > 0 && layout.size.height > 0 && qaReady.compareAndSet(false, true)) {
                    scope.launch(Dispatchers.IO) {
                        File(defaultDataDir(), "ui-ready").createNewFile()
                    }
                }
            }
        } else Modifier
        val windowState = rememberWindowState(size = DpSize(1360.dp, 860.dp), position = WindowPosition.PlatformDefault)
        val trayState = rememberTrayState()
        val icon = remember { appIcon() }

        Tray(icon = icon, state = trayState, tooltip = "GMTask", onAction = { windowState.isMinimized = false })
        LaunchedEffect(Unit) {
            Reminders.run(repository) { title, body -> trayState.sendNotification(Notification(title, body, Notification.Type.Info)) }
        }
        val mainWindowRef = remember { java.util.concurrent.atomic.AtomicReference<java.awt.Window?>(null) }
        LaunchedEffect(Unit) {
            // «دستیار»: the global shortcuts work while GMTask is in the background, so their
            // messages go to the tray when the window is not in front.
            state.dastyar.showWindow = {
                windowState.isMinimized = false
                mainWindowRef.get()?.let { it.toFront(); it.requestFocus() }
            }
            state.dastyar.notify = { msg ->
                if (mainWindowRef.get()?.isFocused == true) state.notify(msg)
                else trayState.sendNotification(Notification("GMTask", msg, Notification.Type.Info))
            }
            state.dastyar.start()
            if (launchFiles.isNotEmpty()) state.dastyar.receiveFiles(launchFiles)
        }
        LaunchedEffect(Unit) {
            // Explorer starts one GMTask per selected file; gather them for a moment, then open
            // them together in «فایل‌باز».
            val dir = defaultDataDir()
            val pending = LinkedHashSet<File>()
            var lastArrival = 0L
            while (true) {
                kotlinx.coroutines.delay(150)
                val req = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { LaunchInbox.drain(dir) }.getOrNull() } ?: continue
                if (req.files.isNotEmpty()) { pending += req.files; lastArrival = System.currentTimeMillis() }
                if (req.show) state.dastyar.showWindow()
                if (pending.isNotEmpty() && System.currentTimeMillis() - lastArrival >= 450) {
                    state.dastyar.receiveFiles(pending.toList())
                    pending.clear()
                }
            }
        }
        val quit = { state.dastyar.shutdown(); store.close(); exitApplication() }

        state.dastyar.qrText?.let { text ->
            Window(
                onCloseRequest = { state.dastyar.qrText = null },
                state = rememberWindowState(size = DpSize(420.dp, 560.dp), position = WindowPosition.Aligned(androidx.compose.ui.Alignment.Center)),
                title = "QR — GMTask",
                icon = icon,
                alwaysOnTop = true,
                resizable = false,
                onPreviewKeyEvent = { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { state.dastyar.qrText = null; true } else false }
            ) {
                DesktopTheme(state.themePreset, state.themeMode) { com.example.desktop.ui.QrWindowContent(state.dastyar, text) }
            }
        }

        if (state.dastyar.voice.overlayVisible) {
            // «در حال شنیدن»: a small always-on-top strip that never takes the keyboard focus
            // (typing goes to the program the user is dictating into).
            val screen = java.awt.Toolkit.getDefaultToolkit().screenSize
            Window(
                onCloseRequest = { state.dastyar.voice.stop() },
                state = rememberWindowState(
                    size = DpSize(440.dp, 92.dp),
                    position = WindowPosition((screen.width / 2 - 220).dp, (screen.height - 180).dp)
                ),
                title = "تایپ با گفتار — GMTask",
                icon = icon,
                undecorated = true,
                transparent = true,
                resizable = false,
                focusable = false,
                alwaysOnTop = true
            ) {
                DesktopTheme(state.themePreset, state.themeMode) { com.example.desktop.ui.DictationOverlay(state.dastyar.voice) }
            }
        }

        Window(
            onCloseRequest = quit,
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
            mainWindowRef.set(window)
            MenuBar {
                Menu("فایل") {
                    Item("وظیفه جدید", shortcut = KeyShortcut(Key.N, ctrl = true)) { state.screen = Screen.TASKS; state.newTaskRequests++ }
                    Item("همگام‌سازی", shortcut = KeyShortcut(Key.F5)) { state.syncNow() }
                    Separator()
                    Item("خروج") { quit() }
                }
                Menu("نمایش") {
                    Screen.entries.forEachIndexed { i, s -> Item(s.title, shortcut = KeyShortcut(NUMBER_KEYS[i], ctrl = true)) { state.screen = s } }
                }
            }
            androidx.compose.runtime.key(state.persianDigits) {
                com.example.calendar.PersianText.usePersianDigits = state.persianDigits
                DesktopTheme(state.themePreset, state.themeMode) { AppShell(state, qaLayout) }
            }
        }
    }
}

private val NUMBER_KEYS = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six)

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
