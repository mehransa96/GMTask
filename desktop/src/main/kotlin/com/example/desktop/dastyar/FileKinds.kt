package com.example.desktop.dastyar

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

enum class FileKind { IMAGE, VIDEO, AUDIO, PDF, SHEET, ARCHIVE, OTHER }

object FileKinds {
    val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "tif", "tiff", "avif", "heic", "ico")
    val VIDEO_EXT = setOf("mp4", "mkv", "mov", "avi", "webm", "wmv", "flv", "m4v", "3gp", "ts", "mpg", "mpeg")
    val AUDIO_EXT = setOf("mp3", "wav", "m4a", "aac", "flac", "ogg", "opus", "wma", "amr")
    val SHEET_EXT = setOf("xlsx", "xlsm", "csv")

    fun of(file: File): FileKind = when (file.extension.lowercase()) {
        in IMAGE_EXT -> FileKind.IMAGE
        in VIDEO_EXT -> FileKind.VIDEO
        in AUDIO_EXT -> FileKind.AUDIO
        "pdf" -> FileKind.PDF
        in SHEET_EXT -> FileKind.SHEET
        "zip" -> FileKind.ARCHIVE
        else -> FileKind.OTHER
    }
}

/** Result of one tool run on one source file. */
data class ToolResult(val source: File, val outputs: List<File>, val error: String? = null)

/**
 * Where outputs go: beside the source (default) or into one chosen folder, named
 * `<name>-<suffix>[-<timestamp>].<ext>` and never overwriting an existing file.
 */
class OutputPlan(val folder: File? = null, val timestamp: Boolean = false, private val clock: () -> Date = { Date() }) {
    fun dirFor(source: File): File = (folder ?: source.absoluteFile.parentFile).also { it.mkdirs() }

    fun fileFor(source: File, suffix: String, ext: String): File {
        val stamp = if (timestamp) "-" + SimpleDateFormat("yyyyMMdd-HHmmss").format(clock()) else ""
        val name = source.nameWithoutExtension + (if (suffix.isNotEmpty()) "-$suffix" else "") + stamp + "." + ext.removePrefix(".")
        return unique(File(dirFor(source), name))
    }

    companion object {
        /** `a.png`, then `a (1).png`, `a (2).png`… */
        fun unique(f: File): File {
            if (!f.exists()) return f
            var i = 1
            while (true) {
                val c = File(f.parentFile, "${f.nameWithoutExtension} ($i)" + (if (f.extension.isNotEmpty()) ".${f.extension}" else ""))
                if (!c.exists()) return c
                i++
            }
        }
    }
}

/** Runs [block] for each file, turning failures into per-file errors instead of aborting the batch. */
inline fun eachFile(files: List<File>, cancelled: () -> Boolean = { false }, onProgress: (Int, Int, File) -> Unit = { _, _, _ -> }, block: (File) -> List<File>): List<ToolResult> {
    val results = ArrayList<ToolResult>()
    for ((i, f) in files.withIndex()) {
        if (cancelled()) break
        onProgress(i + 1, files.size, f)
        results += try {
            ToolResult(f, block(f))
        } catch (e: Exception) {
            ToolResult(f, emptyList(), if (cancelled()) "لغو شد" else (e.message ?: e.javaClass.simpleName))
        }
    }
    return results
}
