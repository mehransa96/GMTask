package com.example.desktop.dastyar

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg

/**
 * «ارسال به فایل‌باز» in Explorer's right-click menu for every file (per user, under
 * HKCU\Software\Classes\*\shell). Explorer starts GMTask once per selected file with
 * `--files "<path>"`; the running copy gathers them (see LaunchInbox).
 */
object ExplorerMenu {
    const val KEY = "Software\\Classes\\*\\shell\\GMTask.FileBaz"
    const val TITLE = "ارسال به فایل‌باز GMTask"

    /** The installed GMTask.exe (set by the jpackage launcher); null when run from Gradle/IDE. */
    val appExe: String? get() = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }

    val isAvailable get() = WindowsBridge.isWindows && appExe != null

    fun command(exe: String) = "\"$exe\" --files \"%1\""

    fun isEnabled(): Boolean = WindowsBridge.isWindows && runCatching {
        Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, "$KEY\\command")
    }.getOrDefault(false)

    /** Adds (or updates, after the app moved) the menu item. */
    fun enable(exe: String = appExe ?: throw IllegalStateException("این گزینه فقط در نسخه نصب‌شده GMTask کار می‌کند")) {
        val root = WinReg.HKEY_CURRENT_USER
        Advapi32Util.registryCreateKey(root, KEY)
        Advapi32Util.registrySetStringValue(root, KEY, "", TITLE)
        Advapi32Util.registrySetStringValue(root, KEY, "Icon", exe)
        Advapi32Util.registrySetStringValue(root, KEY, "MultiSelectModel", "Player")
        Advapi32Util.registryCreateKey(root, "$KEY\\command")
        Advapi32Util.registrySetStringValue(root, "$KEY\\command", "", command(exe))
    }

    fun disable() {
        val root = WinReg.HKEY_CURRENT_USER
        if (Advapi32Util.registryKeyExists(root, "$KEY\\command")) Advapi32Util.registryDeleteKey(root, "$KEY\\command")
        if (Advapi32Util.registryKeyExists(root, KEY)) Advapi32Util.registryDeleteKey(root, KEY)
    }

    /** Keeps the command pointing at the current GMTask.exe (paths change after reinstalling elsewhere). */
    fun refresh() {
        val exe = appExe ?: return
        if (!isEnabled()) return
        val current = runCatching { Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, "$KEY\\command", "") }.getOrNull()
        if (current != command(exe)) runCatching { enable(exe) }
    }
}
