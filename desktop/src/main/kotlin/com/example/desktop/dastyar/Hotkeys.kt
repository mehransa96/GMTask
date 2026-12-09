package com.example.desktop.dastyar

import com.sun.jna.platform.win32.BaseTSD
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage

/** A global shortcut such as Ctrl+Alt+L, parsed from and shown as text. */
data class Hotkey(val ctrl: Boolean, val alt: Boolean, val shift: Boolean, val win: Boolean, val key: String) {
    /** Win32 `MOD_*` flags. */
    val modifiers get() = (if (alt) 1 else 0) or (if (ctrl) 2 else 0) or (if (shift) 4 else 0) or (if (win) 8 else 0)

    /** Win32 virtual-key code of [key]. */
    val virtualKey: Int? get() = VK[key]

    override fun toString() = listOfNotNull("Ctrl".takeIf { ctrl }, "Alt".takeIf { alt }, "Shift".takeIf { shift }, "Win".takeIf { win }, key).joinToString("+")

    companion object {
        private val VK: Map<String, Int> = buildMap {
            ('A'..'Z').forEach { put(it.toString(), it.code) }
            ('0'..'9').forEach { put(it.toString(), it.code) }
            (1..12).forEach { put("F$it", 0x6F + it) }
            put("Space", 0x20); put("Enter", 0x0D); put("Tab", 0x09)
            put("Insert", 0x2D); put("Home", 0x24); put("End", 0x23); put("PageUp", 0x21); put("PageDown", 0x22)
        }

        val KEYS: List<String> get() = VK.keys.toList()

        /** "ctrl + alt + l" → Ctrl+Alt+L; null when there is no key or no modifier. */
        fun parse(text: String?): Hotkey? {
            if (text.isNullOrBlank()) return null
            val parts = text.split('+').map { it.trim() }.filter { it.isNotEmpty() }
            var ctrl = false; var alt = false; var shift = false; var win = false; var key: String? = null
            for (p in parts) when (p.lowercase()) {
                "ctrl", "control" -> ctrl = true
                "alt" -> alt = true
                "shift" -> shift = true
                "win", "windows", "meta" -> win = true
                else -> key = VK.keys.firstOrNull { it.equals(p, ignoreCase = true) } ?: return null
            }
            val k = key ?: return null
            // A bare key (or Shift+key) would swallow ordinary typing everywhere.
            if (!ctrl && !alt && !win) return null
            return Hotkey(ctrl, alt, shift, win, k)
        }

        /** Shortcuts that appear more than once in [map] (same combination for two actions). */
        fun <K> conflicts(map: Map<K, Hotkey?>): Set<K> =
            map.entries.filter { it.value != null }.groupBy { it.value }.values.filter { it.size > 1 }.flatten().map { it.key }.toSet()
    }
}

/** The actions «دستیار» can run from anywhere in Windows. */
enum class HotkeyAction(val id: String, val title: String, val default: String) {
    LAYOUT_FIX("layout", "اصلاح زبان متن انتخاب‌شده", "Ctrl+Alt+L"),
    QR("qr", "ساخت QR از متن انتخاب‌شده", "Ctrl+Alt+Q"),
    SMART("smart", "هوش‌یار متن روی متن انتخاب‌شده", "Ctrl+Alt+J"),
    CLIPBOARD_IMAGE("clipImage", "پردازش تصویر کلیپ‌بورد", "Ctrl+Alt+V"),
    FILEBOX("filebox", "باز کردن فایل‌باز", "Ctrl+Alt+F"),
    DICTATION("dictation", "شروع و توقف تایپ با گفتار", "Ctrl+Alt+Space");
}

/**
 * Global shortcuts (RegisterHotKey on a message-loop thread) and the keyboard/clipboard helpers
 * that read and replace the selection in other programs. Every call is a no-op outside Windows.
 */
object WindowsBridge {
    val isWindows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

    private var loopThread: Thread? = null
    @Volatile private var loopThreadId = 0

    /**
     * Registers [keys] (replacing any earlier registration) and calls [onHotkey] on the loop
     * thread. Returns the actions whose shortcut Windows refused (taken by another program).
     */
    @Synchronized
    fun register(keys: Map<HotkeyAction, Hotkey?>, onHotkey: (HotkeyAction) -> Unit): Set<HotkeyAction> {
        unregisterAll()
        if (!isWindows) return emptySet()
        val failed = java.util.Collections.synchronizedSet(HashSet<HotkeyAction>())
        val ready = java.util.concurrent.CountDownLatch(1)
        val entries = keys.entries.filter { it.value?.virtualKey != null }
        val t = Thread({
            loopThreadId = Kernel32.INSTANCE.GetCurrentThreadId()
            val ids = HashMap<Int, HotkeyAction>()
            entries.forEachIndexed { i, (action, hk) ->
                val id = 0xB000 + i
                if (User32.INSTANCE.RegisterHotKey(null, id, hk!!.modifiers or WinUser.MOD_NOREPEAT, hk.virtualKey!!)) ids[id] = action else failed += action
            }
            ready.countDown()
            val msg = WinUser.MSG()
            while (User32.INSTANCE.GetMessage(msg, null, 0, 0) > 0) {
                if (msg.message == WinUser.WM_HOTKEY) ids[msg.wParam.toInt()]?.let { a -> runCatching { onHotkey(a) } }
            }
            ids.keys.forEach { User32.INSTANCE.UnregisterHotKey(null, it) }
        }, "gmtask-hotkeys")
        t.isDaemon = true
        t.start()
        ready.await(3, java.util.concurrent.TimeUnit.SECONDS)
        loopThread = t
        return failed.toSet()
    }

    @Synchronized
    fun unregisterAll() {
        val t = loopThread ?: return
        if (isWindows && loopThreadId != 0) User32.INSTANCE.PostThreadMessage(loopThreadId, WinUser.WM_QUIT, WinDef.WPARAM(0), WinDef.LPARAM(0))
        t.join(2000)
        loopThread = null
        loopThreadId = 0
    }

    // ------------------------------------------------------------------------------- keyboard --

    private const val VK_SHIFT = 0x10
    private const val VK_CONTROL = 0x11
    private const val VK_MENU = 0x12
    private const val VK_LWIN = 0x5B
    private const val VK_RWIN = 0x5C
    private const val VK_A = 0x41
    private const val VK_C = 0x43
    private const val VK_V = 0x56

    private fun key(vk: Int, up: Boolean) = WinUser.INPUT().apply {
        type = WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD.toLong())
        input.setType("ki")
        input.ki.wVk = WinDef.WORD(vk.toLong())
        input.ki.wScan = WinDef.WORD(0)
        input.ki.dwFlags = WinDef.DWORD(if (up) WinUser.KEYBDINPUT.KEYEVENTF_KEYUP.toLong() else 0L)
        input.ki.time = WinDef.DWORD(0)
        input.ki.dwExtraInfo = BaseTSD.ULONG_PTR(0)
    }

    private fun send(inputs: List<WinUser.INPUT>) {
        if (!isWindows || inputs.isEmpty()) return
        @Suppress("UNCHECKED_CAST")
        val arr = WinUser.INPUT().toArray(inputs.size) as Array<WinUser.INPUT>
        inputs.forEachIndexed { i, src ->
            arr[i].type = src.type
            arr[i].input.setType("ki")
            arr[i].input.ki.wVk = src.input.ki.wVk
            arr[i].input.ki.wScan = src.input.ki.wScan
            arr[i].input.ki.dwFlags = src.input.ki.dwFlags
            arr[i].input.ki.time = src.input.ki.time
            arr[i].input.ki.dwExtraInfo = src.input.ki.dwExtraInfo
        }
        User32.INSTANCE.SendInput(WinDef.DWORD(arr.size.toLong()), arr, arr[0].size())
    }

    private fun chord(vararg vks: Int) = send(vks.map { key(it, false) } + vks.reversed().map { key(it, true) })

    /** Waits until the user lets go of the shortcut's modifiers, so Ctrl+C is not sent as Ctrl+Alt+C. */
    private fun waitModifiersReleased(timeoutMs: Long = 1500) {
        if (!isWindows) return
        val mods = listOf(VK_SHIFT, VK_CONTROL, VK_MENU, VK_LWIN, VK_RWIN)
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (mods.none { User32.INSTANCE.GetAsyncKeyState(it).toInt() and 0x8000 != 0 }) return
            Thread.sleep(25)
        }
        send(mods.map { key(it, true) })
    }

    fun copySelection() { waitModifiersReleased(); chord(VK_CONTROL, VK_C); Thread.sleep(180) }
    fun selectAll() { waitModifiersReleased(); chord(VK_CONTROL, VK_A); Thread.sleep(60) }
    fun paste() { waitModifiersReleased(); chord(VK_CONTROL, VK_V); Thread.sleep(150) }

    private const val VK_RETURN = 0x0D
    private const val KEYEVENTF_UNICODE = 0x0004

    private fun unicodeKey(code: Int, up: Boolean) = key(0, up).apply {
        input.ki.wScan = WinDef.WORD(code.toLong())
        input.ki.dwFlags = WinDef.DWORD((KEYEVENTF_UNICODE or if (up) WinUser.KEYBDINPUT.KEYEVENTF_KEYUP else 0).toLong())
    }

    /**
     * Types [text] into the focused program as Unicode key presses (no clipboard, any keyboard
     * layout); "\n" becomes Enter. Sent in small batches so slow programs keep up.
     */
    fun typeText(text: String) {
        if (!isWindows || text.isEmpty()) return
        waitModifiersReleased()
        val inputs = ArrayList<WinUser.INPUT>()
        for (ch in text) {
            if (ch == '\n') { inputs += key(VK_RETURN, false); inputs += key(VK_RETURN, true); continue }
            if (ch == '\r') continue
            // UTF-16 code units; surrogate pairs are sent one unit at a time, as Windows expects.
            inputs += unicodeKey(ch.code, false); inputs += unicodeKey(ch.code, true)
        }
        inputs.chunked(64).forEach { send(it); Thread.sleep(5) }
    }

    /** The window that has the keyboard focus now (null outside Windows). */
    fun foregroundWindow(): WinDef.HWND? = if (isWindows) User32.INSTANCE.GetForegroundWindow() else null

    // ------------------------------------------------------------------------------ clipboard --

    private val clipboard get() = Toolkit.getDefaultToolkit().systemClipboard

    fun clipboardText(): String? = runCatching {
        clipboard.takeIf { it.isDataFlavorAvailable(DataFlavor.stringFlavor) }?.getData(DataFlavor.stringFlavor) as String?
    }.getOrNull()

    fun setClipboardText(text: String) {
        runCatching { clipboard.setContents(StringSelection(text), null) }
    }

    fun clipboardImage(): BufferedImage? = runCatching {
        if (!clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor)) return null
        val img = clipboard.getData(DataFlavor.imageFlavor) as? java.awt.Image ?: return null
        img as? BufferedImage ?: BufferedImage(img.getWidth(null), img.getHeight(null), BufferedImage.TYPE_INT_ARGB).also {
            it.createGraphics().apply { drawImage(img, 0, 0, null); dispose() }
        }
    }.getOrNull()

    fun setClipboardImage(img: BufferedImage) {
        runCatching { clipboard.setContents(ImageSelection(img), null) }
    }

    /** Files copied in Explorer (Ctrl+C on files). */
    @Suppress("UNCHECKED_CAST")
    fun clipboardFiles(): List<java.io.File> = runCatching {
        if (!clipboard.isDataFlavorAvailable(DataFlavor.javaFileListFlavor)) emptyList()
        else (clipboard.getData(DataFlavor.javaFileListFlavor) as List<java.io.File>)
    }.getOrDefault(emptyList())

    /**
     * Copies the selection of the focused program (Ctrl+C) and returns it, putting the previous
     * clipboard text back afterwards. With [selectAllIfEmpty] an empty selection selects all first.
     */
    fun readSelection(selectAllIfEmpty: Boolean = false): Selection {
        val before = clipboardText()
        val marker = "__gmtask_${System.nanoTime()}__"
        setClipboardText(marker)
        copySelection()
        var sel = clipboardText()
        if ((sel == null || sel == marker || sel.isEmpty()) && selectAllIfEmpty) {
            selectAll(); copySelection(); sel = clipboardText()
        }
        val got = sel?.takeIf { it != marker } ?: ""
        return Selection(got) { if (before != null) setClipboardText(before) }
    }

    /** Puts [text] in place of the selection in the focused program, then restores the clipboard. */
    fun replaceSelection(text: String, restore: () -> Unit) {
        setClipboardText(text)
        paste()
        Thread.sleep(300)
        restore()
    }

    class Selection(val text: String, val restoreClipboard: () -> Unit)

    private class ImageSelection(private val img: java.awt.Image) : java.awt.datatransfer.Transferable {
        override fun getTransferDataFlavors() = arrayOf(DataFlavor.imageFlavor)
        override fun isDataFlavorSupported(flavor: DataFlavor) = flavor == DataFlavor.imageFlavor
        override fun getTransferData(flavor: DataFlavor): Any {
            if (flavor != DataFlavor.imageFlavor) throw java.awt.datatransfer.UnsupportedFlavorException(flavor)
            return img
        }
    }
}
