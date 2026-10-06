package com.example.desktop.ui

import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/**
 * Asks where to save [text] as a UTF-8 .txt file (suggesting [suggestedName]) and writes it.
 * Returns the saved file, or null when the dialog was cancelled. Write errors are thrown.
 */
fun saveTextFile(title: String, suggestedName: String, text: String): File? {
    val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE)
    dialog.file = suggestedName
    dialog.isVisible = true
    val chosen = dialog.files.firstOrNull() ?: return null
    val target = if (chosen.name.contains('.')) chosen else File(chosen.parentFile, chosen.name + ".txt")
    writeTextFile(target, text)
    return target
}

/** Writes [text] to [target] as UTF-8, whatever its length. */
fun writeTextFile(target: File, text: String) {
    target.writeText(if (text.endsWith("\n")) text else text + "\n", Charsets.UTF_8)
}
