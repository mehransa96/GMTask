package com.example.desktop.dastyar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.desktop.data.DesktopStore
import com.example.desktop.security.SecretStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Tabs of the «دستیار» screen. */
enum class DastyarTab(val title: String) {
    TEXT("ابزار متن"), SMART("هوش‌یار متن"), VOICE("تایپ با گفتار"), FILES("فایل‌باز"), IMAGES("تصویرباز"), SETTINGS("میان‌برها و تنظیمات")
}

/**
 * State and actions of «دستیار» (the tools ported from Dastyar Farsi): settings in the app's
 * settings table, the API key in [SecretStore], and the global Windows shortcuts.
 *
 * [showWindow] brings the main window to the front; [notify] shows a tray notification.
 */
class DastyarState(
    private val store: DesktopStore,
    private val scope: CoroutineScope,
    val dataDir: File,
    private val secrets: SecretStore = SecretStore(store)
) {
    var showWindow: () -> Unit = {}
    var notify: (String) -> Unit = {}
    /** Opens the «دستیار» screen on [tab] (set by AppState). */
    var openTab: (DastyarTab) -> Unit = {}

    val ffmpeg = Ffmpeg(dataDir)
    val imageTools = ImageTools(ffmpeg)
    /** «تایپ با گفتار» (its notifications go through [notify], set later by Main). */
    val voice = VoiceTyping(store, scope, dataDir) { msg -> notify(msg) }
    val fileBaz = FileBaz(ffmpeg, imageTools) { samples, cancelled, onProgress -> voice.transcribe(samples, cancelled, onProgress) }
    val imageBaz = ImageBaz(imageTools)
    val share = PhoneShare()

    var tab by mutableStateOf(DastyarTab.TEXT)

    // ------------------------------------------------------------------------------ settings --

    private fun get(key: String) = store.getSetting("dastyar.$key")
    private fun put(key: String, value: String?) = scope.launch(Dispatchers.IO) { store.setSetting("dastyar.$key", value) }

    var keyboardVariant by mutableStateOf(KeyboardLayout.Variant.fromId(get("keyboardVariant")))
        private set
    fun chooseKeyboardVariant(v: KeyboardLayout.Variant) { keyboardVariant = v; put("keyboardVariant", v.id) }

    var hotkeysEnabled by mutableStateOf(get("hotkeysEnabled") != "false")
        private set
    var hotkeys by mutableStateOf(HotkeyAction.entries.associateWith { a -> Hotkey.parse(get("hotkey.${a.id}") ?: a.default) })
        private set
    /** Actions whose shortcut Windows refused (another program owns it). */
    var hotkeyErrors by mutableStateOf(emptySet<HotkeyAction>())
        private set

    /** The shortcut of [action] as shown in hints, e.g. "Ctrl+Alt+L". */
    fun hotkeyLabel(action: HotkeyAction): String = hotkeys[action]?.takeIf { hotkeysEnabled }?.toString() ?: "میان‌بر آن"

    fun chooseHotkeysEnabled(on: Boolean) { hotkeysEnabled = on; put("hotkeysEnabled", on.toString()); registerHotkeys() }

    /** Saves a shortcut (null clears it). Returns an error message instead when it is invalid or taken here. */
    fun chooseHotkey(action: HotkeyAction, text: String): String? {
        val hk = if (text.isBlank()) null else Hotkey.parse(text) ?: return "میان‌بر نامعتبر است؛ مثل Ctrl+Alt+L و دست‌کم با Ctrl، Alt یا Win"
        val next = hotkeys + (action to hk)
        if (action in Hotkey.conflicts(next)) return "این ترکیب برای کار دیگری انتخاب شده است"
        hotkeys = next
        put("hotkey.${action.id}", hk?.toString() ?: "")
        registerHotkeys()
        return null
    }

    var aiModel by mutableStateOf(get("aiModel") ?: SmartText.DEFAULT_MODEL)
        private set
    fun chooseAiModel(m: String) { aiModel = m.trim().ifEmpty { SmartText.DEFAULT_MODEL }; put("aiModel", aiModel) }

    var hasApiKey by mutableStateOf(false)
        private set
    fun saveApiKey(key: String) = scope.launch(Dispatchers.IO) {
        runCatching { secrets.put(KEY_API, key.trim().ifEmpty { null }) }
            .onSuccess { hasApiKey = key.isNotBlank() }
            .onFailure { notify("تغییر کلید ذخیره نشد. دسترسی به فضای امن ویندوز را بررسی کنید.") }
    }

    var outputDir by mutableStateOf(get("outputDir")?.takeIf { it.isNotBlank() }?.let(::File))
        private set
    fun chooseOutputDir(dir: File?) { outputDir = dir; put("outputDir", dir?.path ?: "") }
    var timestampNames by mutableStateOf(get("timestamp") == "true")
        private set
    fun chooseTimestampNames(on: Boolean) { timestampNames = on; put("timestamp", on.toString()) }

    var imageMode by mutableStateOf(ImageBaz.Mode.fromId(get("imageMode")))
        private set
    fun chooseImageMode(m: ImageBaz.Mode) { imageMode = m; put("imageMode", m.id) }
    var imageQuality by mutableStateOf(get("imageQuality")?.toIntOrNull()?.coerceIn(30, 100) ?: 82)
        private set
    fun chooseImageQuality(q: Int) { imageQuality = q.coerceIn(30, 100); put("imageQuality", imageQuality.toString()) }
    var imageWidths by mutableStateOf(get("imageWidths")?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.filter { it > 0 } ?: listOf(1920, 1280, 640))
        private set
    fun chooseImageWidths(text: String) {
        imageWidths = text.split(',', '،', ' ').mapNotNull { com.example.calendar.PersianText.toLatinDigits(it.trim()).toIntOrNull() }.filter { it in 16..10000 }.distinct()
        put("imageWidths", imageWidths.joinToString(","))
    }
    var imageCopyLargest by mutableStateOf(get("imageCopyLargest") != "false")
        private set
    fun chooseImageCopyLargest(on: Boolean) { imageCopyLargest = on; put("imageCopyLargest", on.toString()) }
    val imageOutputDir: File get() = outputDir?.let { File(it, "images") } ?: File(System.getProperty("user.home"), "Documents/GMTask/images")

    // ------------------------------------------------------------------------------ text tools --

    /** «هوش‌یار متن» input, result and progress. */
    var smartInput by mutableStateOf("")
    var smartResult by mutableStateOf("")
    var smartBusy by mutableStateOf(false)
        private set
    /** The window the text came from (Ctrl+Alt+J), for «جایگزینی». */
    private var smartTarget by mutableStateOf<com.sun.jna.platform.win32.WinDef.HWND?>(null)
    val canReplaceInSource get() = smartTarget != null

    /** Text shown in the QR window, or null when it is closed. */
    var qrText by mutableStateOf<String?>(null)

    fun runSmart(mode: SmartText.Mode, extra: String?) {
        if (smartBusy) return
        smartBusy = true
        scope.launch {
            try {
                val key = withContext(Dispatchers.IO) { secrets.get(KEY_API) }
                smartResult = withContext(Dispatchers.IO) { SmartText.process(key, aiModel, mode, smartInput, extra) }
            } catch (e: Exception) {
                notify(e.message ?: "خطا در هوش‌یار متن")
            } finally {
                smartBusy = false
            }
        }
    }

    /** Puts the result back in place of the original selection (focus returns to that window). */
    fun replaceInSource() {
        val target = smartTarget ?: return
        val text = smartResult.takeIf { it.isNotBlank() } ?: return
        scope.launch(Dispatchers.IO) {
            val before = WindowsBridge.clipboardText()
            com.sun.jna.platform.win32.User32.INSTANCE.SetForegroundWindow(target)
            Thread.sleep(250)
            WindowsBridge.replaceSelection(text) { before?.let(WindowsBridge::setClipboardText) }
            smartTarget = null
        }
    }

    // --------------------------------------------------------------------------------- files --

    val files = mutableStateListOf<File>()
    var results by mutableStateOf<List<ToolResult>>(emptyList())
        private set
    var progress by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    private var job: Ffmpeg.Job? = null
    var fileOptions by mutableStateOf(FileOptions())
    var shareUrl by mutableStateOf<String?>(null)
        private set

    fun addFiles(list: List<File>) {
        val fresh = list.filter { f -> f.exists() && files.none { it.absolutePath == f.absolutePath } }
        files.addAll(fresh)
    }

    fun runFileOp(op: FileOp) = launchJob { job ->
        fileBaz.run(op, files.toList(), OutputPlan(outputDir?.let { File(it, "files") }, timestampNames), fileOptions, job) { i, n, f, pct ->
            progress = "${f.name} (${fa(i)} از ${fa(n)})" + if (pct > 0) " — ${fa(pct)}٪" else ""
        }
    }

    fun runImageBaz(list: List<File> = files.toList()) = launchJob { _ ->
        imageBaz.process(list, ImageBaz.Options(imageMode, imageWidths, imageQuality, imageOutputDir, timestampNames)) { i, n, f ->
            progress = "${f.name} (${fa(i)} از ${fa(n)})"
        }
    }

    private fun launchJob(block: (Ffmpeg.Job) -> List<ToolResult>) {
        if (busy) return
        val j = Ffmpeg.Job()
        job = j
        busy = true
        progress = "در حال پردازش…"
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { block(j) }
                results = r
                val ok = r.count { it.error == null }
                notify(if (ok == r.size) "${fa(ok)} فایل پردازش شد" else "${fa(ok)} از ${fa(r.size)} فایل پردازش شد")
            } catch (e: Exception) {
                notify(e.message ?: "خطا در پردازش")
            } finally {
                busy = false
                progress = null
                job = null
            }
        }
    }

    fun cancel() { job?.cancel() }

    var ffmpegInstalling by mutableStateOf<Int?>(null)
        private set
    var ffmpegInstalled by mutableStateOf(ffmpeg.isInstalled)
        private set

    fun installFfmpeg() {
        if (ffmpegInstalling != null) return
        ffmpegInstalling = -1
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ffmpeg.install(onProgress = { ffmpegInstalling = it }) }
                ffmpegInstalled = true
                notify("FFmpeg نصب شد")
            } catch (e: Exception) {
                notify(e.message ?: "نصب FFmpeg ناموفق بود")
            } finally {
                ffmpegInstalling = null
            }
        }
    }

    fun startShare() = scope.launch(Dispatchers.IO) {
        try { shareUrl = share.start(files.toList()) } catch (e: Exception) { notify(e.message ?: "ارسال ناموفق بود") }
    }

    fun stopShare() { share.stop(); shareUrl = null }

    // ------------------------------------------------------------------------- explorer menu --

    /** «ارسال به فایل‌باز» in Explorer's right-click menu (installed app on Windows only). */
    var explorerMenu by mutableStateOf(false)
        private set

    fun chooseExplorerMenu(on: Boolean) = scope.launch(Dispatchers.IO) {
        try {
            if (on) ExplorerMenu.enable() else ExplorerMenu.disable()
            explorerMenu = ExplorerMenu.isEnabled()
            notify(if (on) "گزینه «${ExplorerMenu.TITLE}» به منوی کلیک‌راست اضافه شد" else "گزینه از منوی کلیک‌راست برداشته شد")
        } catch (e: Exception) {
            notify(e.message ?: "تغییر منوی کلیک‌راست ناموفق بود")
        }
    }

    /** Files from Explorer (or a second launch): added to «فایل‌باز», which opens in front. */
    fun receiveFiles(list: List<File>) {
        addFiles(list)
        openTab(DastyarTab.FILES)
        showWindow()
    }

    // ------------------------------------------------------------------------------ hotkeys --

    fun start() {
        scope.launch(Dispatchers.IO) {
            hasApiKey = secrets.get(KEY_API) != null
            if (WindowsBridge.isWindows) {
                runCatching { ExplorerMenu.refresh() }
                explorerMenu = ExplorerMenu.isEnabled()
            }
        }
        registerHotkeys()
    }

    fun shutdown() {
        WindowsBridge.unregisterAll()
        share.stop()
        voice.shutdown()
    }

    fun registerHotkeys() {
        if (!WindowsBridge.isWindows) return
        val map = if (hotkeysEnabled) hotkeys else emptyMap()
        scope.launch(Dispatchers.IO) {
            val failed = WindowsBridge.register(map) { action -> scope.launch(Dispatchers.IO) { runHotkey(action) } }
            hotkeyErrors = failed
        }
    }

    private suspend fun runHotkey(action: HotkeyAction) {
        try {
            when (action) {
                HotkeyAction.LAYOUT_FIX -> {
                    val sel = WindowsBridge.readSelection(selectAllIfEmpty = true)
                    if (sel.text.isEmpty()) { sel.restoreClipboard(); return }
                    WindowsBridge.replaceSelection(KeyboardLayout.fix(sel.text, keyboardVariant), sel.restoreClipboard)
                }
                HotkeyAction.QR -> {
                    val sel = WindowsBridge.readSelection()
                    sel.restoreClipboard()
                    val text = sel.text.ifEmpty { WindowsBridge.clipboardText().orEmpty() }
                    if (text.isEmpty()) notify("متنی برای ساخت QR پیدا نشد")
                    else withContext(Dispatchers.Main) { qrText = text }
                }
                HotkeyAction.SMART -> {
                    val target = com.sun.jna.platform.win32.User32.INSTANCE.GetForegroundWindow()
                    val sel = WindowsBridge.readSelection()
                    sel.restoreClipboard()
                    withContext(Dispatchers.Main) {
                        smartTarget = target
                        if (sel.text.isNotEmpty()) { smartInput = sel.text; smartResult = "" }
                        openTab(DastyarTab.SMART)
                        showWindow()
                    }
                }
                HotkeyAction.CLIPBOARD_IMAGE -> processClipboardImage()
                HotkeyAction.FILEBOX -> withContext(Dispatchers.Main) { receiveFiles(WindowsBridge.clipboardFiles()) }
                HotkeyAction.DICTATION -> withContext(Dispatchers.Main) { voice.toggle(VoiceTyping.Mode.TYPE) }
            }
        } catch (e: Exception) {
            notify(e.message ?: "خطا")
        }
    }

    /** «تصویر کلیپ‌بورد»: runs «تصویرباز» on the copied image and copies the largest result back. */
    suspend fun processClipboardImage() {
        val img = WindowsBridge.clipboardImage() ?: run { notify("تصویری در کلیپ‌بورد نیست"); return }
        val tmp = File(System.getProperty("java.io.tmpdir"), "gmtask-clip-${System.currentTimeMillis()}.png")
        javax.imageio.ImageIO.write(img, "png", tmp)
        try {
            val res = withContext(Dispatchers.IO) { imageBaz.process(listOf(tmp), ImageBaz.Options(imageMode, imageWidths, imageQuality, imageOutputDir, true)) }
            withContext(Dispatchers.Main) { results = res }
            val outs = res.flatMap { it.outputs }
            if (imageCopyLargest) {
                outs.filter { it.extension.lowercase() in setOf("webp", "png") }
                    .mapNotNull { f -> runCatching { imageTools.read(f) }.getOrNull() }
                    .maxByOrNull { it.width }
                    ?.let(WindowsBridge::setClipboardImage)
            }
            res.firstOrNull { it.error != null }?.let { notify(it.error!!) } ?: notify("تصویر کلیپ‌بورد پردازش شد (${fa(outs.size)} خروجی)")
        } finally {
            tmp.delete()
        }
    }

    companion object {
        const val KEY_API = "dastyar.anthropicKey"
        fun fa(n: Int) = com.example.calendar.PersianText.toPersianDigits(n.toString())
    }
}
