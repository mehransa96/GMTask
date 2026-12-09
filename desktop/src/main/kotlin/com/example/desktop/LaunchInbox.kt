package com.example.desktop

import java.io.File
import java.util.UUID

/**
 * Hands requests from a second launch to the running GMTask: files from Explorer's
 * «ارسال به فایل‌باز» (`--files <path>…`) or a plain "show the window". The second copy writes a
 * small file into `<data>/inbox` and exits; the running copy polls the folder.
 */
object LaunchInbox {
    /** The paths after `--files` (Explorer passes one per launch; several are accepted). */
    fun filesFromArgs(args: Array<String>): List<File> {
        val i = args.indexOf("--files")
        if (i < 0) return emptyList()
        return args.drop(i + 1).filter { !it.startsWith("--") && it.isNotBlank() }.map { File(it) }
    }

    fun dir(dataDir: File) = File(dataDir, "inbox")

    /** Leaves a request for the running copy: [files], or an empty list to bring its window up. */
    fun send(dataDir: File, files: List<File>) {
        val d = dir(dataDir).also { it.mkdirs() }
        val name = "${System.currentTimeMillis()}-${UUID.randomUUID()}"
        val tmp = File(d, "$name.tmp")
        tmp.writeText(files.joinToString("\n") { it.absolutePath }, Charsets.UTF_8)
        // Renamed when complete, so the reader never sees half a file.
        if (!tmp.renameTo(File(d, "$name.req"))) tmp.delete()
    }

    data class Requests(val files: List<File>, val show: Boolean)

    /** Reads and removes waiting requests; ones older than [maxAgeMs] (left by a crash) are dropped unread. */
    fun drain(dataDir: File, maxAgeMs: Long = 60_000): Requests {
        val reqs = dir(dataDir).listFiles { f -> f.isFile && f.name.endsWith(".req") }.orEmpty().sortedBy { it.name }
        val files = ArrayList<File>()
        var show = false
        val now = System.currentTimeMillis()
        for (r in reqs) {
            if (now - r.lastModified() > maxAgeMs) { r.delete(); continue }
            val lines = runCatching { r.readText(Charsets.UTF_8) }.getOrDefault("").lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) show = true else files += lines.map(::File)
            r.delete()
        }
        // Stale half-written files from a crashed launch.
        dir(dataDir).listFiles { f -> f.name.endsWith(".tmp") && System.currentTimeMillis() - f.lastModified() > 60_000 }?.forEach { it.delete() }
        return Requests(files.distinctBy { it.absolutePath }, show)
    }
}
