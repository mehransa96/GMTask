package com.example.desktop.dastyar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.desktop.data.DesktopStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * «تایپ با گفتار»: offline Persian dictation into any program (Windows), the speech models, and
 * speech to text for files. Settings live in the app's settings table under `dastyar.voice.*`.
 */
class VoiceTyping(
    private val store: DesktopStore,
    private val scope: CoroutineScope,
    dataDir: File,
    private val notify: (String) -> Unit
) {
    enum class Mode { TYPE, TEST }
    enum class Status { IDLE, STARTING, LISTENING, STOPPING }

    val models = SpeechModels(dataDir)
    private val recognizer = SpeechRecognizer()

    // ------------------------------------------------------------------------------ settings --

    private fun get(key: String) = store.getSetting("dastyar.voice.$key")
    private fun put(key: String, value: String?) = scope.launch(Dispatchers.IO) { store.setSetting("dastyar.voice.$key", value) }

    var enabled by mutableStateOf(get("enabled") != "false")
        private set
    fun chooseEnabled(on: Boolean) { enabled = on; put("enabled", on.toString()); if (!on && status != Status.IDLE && mode == Mode.TYPE) stop() }

    var modelId by mutableStateOf(SpeechModels.byId(get("model")).id)
        private set
    fun chooseModel(m: SpeechModel) { modelId = m.id; put("model", m.id) }

    var customDir by mutableStateOf(get("customDir")?.takeIf { it.isNotBlank() })
        private set
    /** Uses a model folder of the user's own (model.onnx + tokens.txt); null goes back to the catalogue. */
    fun chooseCustomDir(dir: File?): String? {
        if (dir != null && !SpeechModels.isModelDir(dir)) return "در این پوشه model.onnx و tokens.txt پیدا نشد"
        customDir = dir?.path
        put("customDir", dir?.path ?: "")
        return null
    }

    var stability by mutableStateOf(get("stability")?.toIntOrNull()?.coerceIn(1, 4) ?: 2)
        private set
    fun chooseStability(v: Int) { stability = v.coerceIn(1, 4); put("stability", stability.toString()) }

    var punctuation by mutableStateOf(get("punctuation") != "false")
        private set
    fun choosePunctuation(on: Boolean) { punctuation = on; put("punctuation", on.toString()) }

    var persianDigits by mutableStateOf(get("persianDigits") != "false")
        private set
    fun choosePersianDigits(on: Boolean) { persianDigits = on; put("persianDigits", on.toString()) }

    var incremental by mutableStateOf(get("incremental") != "false")
        private set
    fun chooseIncremental(on: Boolean) { incremental = on; put("incremental", on.toString()) }

    var intervalMs by mutableStateOf(get("intervalMs")?.toIntOrNull()?.coerceIn(400, 2000) ?: 750)
        private set
    fun chooseInterval(ms: Int) { intervalMs = ms.coerceIn(400, 2000); put("intervalMs", intervalMs.toString()) }

    var threads by mutableStateOf(get("threads")?.toIntOrNull()?.coerceIn(1, 8) ?: 2)
        private set
    fun chooseThreads(n: Int) { threads = n.coerceIn(1, 8); put("threads", threads.toString()) }

    var microphone by mutableStateOf(get("mic")?.takeIf { it.isNotBlank() })
        private set
    fun chooseMicrophone(name: String?) { microphone = name; put("mic", name ?: "") }

    var showOverlay by mutableStateOf(get("overlay") != "false")
        private set
    fun chooseShowOverlay(on: Boolean) { showOverlay = on; put("overlay", on.toString()) }

    var devices by mutableStateOf<List<String>>(emptyList())
        private set
    fun refreshDevices() = scope.launch(Dispatchers.IO) { devices = Microphone.devices() }

    // -------------------------------------------------------------------------------- models --

    /** Bumped after installs and removals so the UI re-reads what is installed. */
    var modelsVersion by mutableStateOf(0)
        private set
    fun isInstalled(m: SpeechModel): Boolean { modelsVersion; return models.isInstalled(m) }
    val activeDir: File? get() { modelsVersion; return models.activeDir(modelId, customDir) }

    data class Download(val model: SpeechModel, val file: String, val percent: Int)
    var download by mutableStateOf<Download?>(null)
        private set
    private val downloadCancelled = AtomicBoolean(false)

    fun installModel(m: SpeechModel) {
        if (download != null) return
        downloadCancelled.set(false)
        download = Download(m, "", -1)
        scope.launch(Dispatchers.IO) {
            try {
                models.install(m, onProgress = { file, pct -> download = Download(m, file, pct) }, cancelled = { downloadCancelled.get() })
                modelId = m.id
                put("model", m.id)
                notify("مدل «${m.name}» آماده است")
            } catch (e: Exception) {
                notify(e.message ?: "دانلود مدل ناموفق بود")
            } finally {
                download = null
                modelsVersion++
            }
        }
    }

    fun cancelDownload() = downloadCancelled.set(true)

    fun removeModel(m: SpeechModel) {
        if (status != Status.IDLE) { notify("ابتدا تایپ با گفتار را متوقف کنید"); return }
        scope.launch(Dispatchers.IO) {
            recognizer.release()
            models.remove(m)
            modelsVersion++
        }
    }

    // ------------------------------------------------------------------------------ dictation --

    var status by mutableStateOf(Status.IDLE)
        private set
    var mode by mutableStateOf(Mode.TYPE)
        private set
    /** The current utterance as the recogniser hears it so far. */
    var partial by mutableStateOf("")
        private set
    var level by mutableFloatStateOf(0f)
        private set
    /** Typing waits because the user switched to another window; it resumes when they come back. */
    var paused by mutableStateOf(false)
        private set
    /** Text produced in «آزمایش» mode. */
    var testText by mutableStateOf("")

    val isActive get() = status != Status.IDLE
    val overlayVisible get() = showOverlay && isActive && mode == Mode.TYPE

    private val worker: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "gmtask-dictation").apply { isDaemon = true } }
    private var mic: Microphone? = null
    private var core: DictationCore? = null
    private var ticker: ScheduledFuture<*>? = null
    private var focusCheck: ScheduledFuture<*>? = null
    private val finalQueued = AtomicBoolean(false)
    private var target: com.sun.jna.platform.win32.WinDef.HWND? = null
    private val pendingOut = StringBuilder()

    fun toggle(m: Mode = Mode.TYPE) = if (status == Status.IDLE) start(m) else stop()

    fun start(m: Mode = Mode.TYPE) {
        if (status != Status.IDLE) return
        if (m == Mode.TYPE && !enabled) { notify("تایپ با گفتار در تنظیمات خاموش است"); return }
        if (m == Mode.TYPE && !WindowsBridge.isWindows) { notify("تایپ در برنامه‌های دیگر فقط در ویندوز کار می‌کند؛ از «آزمایش» استفاده کنید"); return }
        val dir = activeDir ?: run { notify("ابتدا یک مدل تشخیص گفتار دانلود کنید (زبانه «تایپ با گفتار»)"); return }
        mode = m
        // The window to type into: the one in front when dictation starts (hotkey).
        target = if (m == Mode.TYPE) WindowsBridge.foregroundWindow() else null
        status = Status.STARTING
        partial = ""
        paused = false
        synchronized(pendingOut) { pendingOut.setLength(0) }
        val opts = DictationCore.Options(stability, punctuation, persianDigits, incremental)
        val interval = intervalMs.toLong()
        val threadsNow = threads
        val device = microphone
        worker.execute {
            try {
                recognizer.ensure(dir, threadsNow)
                val c = DictationCore(opts, recognizer::decode, ::output) { partial = it }
                core = c
                val capture = Microphone(device) { chunk ->
                    val endpoint = c.feed(chunk)
                    level = c.level
                    if (endpoint && finalQueued.compareAndSet(false, true)) {
                        worker.execute { try { safely { c.tick(true) } } finally { finalQueued.set(false) } }
                    }
                }
                capture.start()
                mic = capture
                ticker = worker.scheduleWithFixedDelay({ safely { c.tick(false) } }, interval, interval, TimeUnit.MILLISECONDS)
                focusCheck = worker.scheduleWithFixedDelay({ if (paused) safely { output("") } }, 300, 300, TimeUnit.MILLISECONDS)
                status = Status.LISTENING
            } catch (e: Exception) {
                cleanup()
                status = Status.IDLE
                notify(e.message ?: "شروع تایپ با گفتار ناموفق بود")
            }
        }
    }

    fun stop() {
        if (status == Status.IDLE || status == Status.STOPPING) return
        status = Status.STOPPING
        // The microphone stops first; the worker then decodes what is left and types it.
        mic?.stop()
        mic = null
        worker.execute {
            ticker?.cancel(false)
            safely { core?.finish() }
            if (mode == Mode.TYPE && synchronized(pendingOut) { pendingOut.isNotEmpty() }) {
                notify("متن گفته‌شده تایپ نشد چون پنجره عوض شده بود؛ در کلیپ‌بورد است")
                WindowsBridge.setClipboardText(synchronized(pendingOut) { pendingOut.toString().also { pendingOut.setLength(0) } })
            }
            cleanup()
            status = Status.IDLE
        }
    }

    private fun cleanup() {
        mic?.stop(); mic = null
        ticker?.cancel(false); ticker = null
        focusCheck?.cancel(false); focusCheck = null
        core = null
        level = 0f
        partial = ""
        paused = false
    }

    private inline fun safely(block: () -> Unit) {
        try { block() } catch (e: Exception) { notify(e.message ?: "خطا در تشخیص گفتار") }
    }

    /** Types [text] into the target window, or holds it while another window is in front. */
    private fun output(text: String) {
        if (mode == Mode.TEST) {
            if (text.isNotEmpty()) testText += text
            return
        }
        val out = synchronized(pendingOut) {
            pendingOut.append(text)
            val fg = WindowsBridge.foregroundWindow()
            if (target != null && fg != target) { paused = true; return }
            paused = false
            pendingOut.toString().also { pendingOut.setLength(0) }
        }
        if (out.isNotEmpty()) WindowsBridge.typeText(out)
    }

    // ------------------------------------------------------------------------- file to text --

    /** Speech to timed text for «فایل‌باز» (uses the same model and settings). */
    fun transcribe(samples: FloatArray, cancelled: () -> Boolean, onProgress: (Int) -> Unit): List<Transcripts.Item> {
        recognizer.ensure(activeDir, threads)
        val digits = persianDigits
        return Transcripts.transcribe(samples, recognizer::decode, { Transcripts.clean(it, digits) }, cancelled, onProgress)
    }

    fun shutdown() {
        mic?.stop()
        worker.shutdownNow()
        recognizer.release()
    }
}
