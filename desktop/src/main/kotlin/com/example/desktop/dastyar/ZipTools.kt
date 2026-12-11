package com.example.desktop.dastyar

import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object ZipTools {
    /** Packs files and folders (recursively) into one archive. */
    fun create(sources: List<File>, dest: File): File {
        require(sources.isNotEmpty()) { "ابتدا فایل را انتخاب کنید" }
        ZipOutputStream(dest.outputStream().buffered()).use { zip ->
            for (src in sources) {
                if (src.isDirectory) {
                    src.walkTopDown().filter { it.isFile }.forEach { f ->
                        zip.add(f, src.name + "/" + f.relativeTo(src).invariantSeparatorsPath)
                    }
                } else zip.add(src, src.name)
            }
        }
        return dest
    }

    private fun ZipOutputStream.add(f: File, name: String) {
        putNextEntry(ZipEntry(name).apply { time = f.lastModified() })
        f.inputStream().use { it.copyTo(this) }
        closeEntry()
    }

    /**
     * Extracts [zip] into a new folder [destDir]. Entries that would land outside it ("zip slip")
     * stop the extraction before anything is written.
     */
    fun extract(zip: File, destDir: File): File {
        val root = destDir.canonicalFile
        ZipFile(zip).use { zf ->
            val entries = zf.entries().toList()
            for (e in entries) {
                val target = File(root, e.name).canonicalFile
                if (target != root && !target.path.startsWith(root.path + File.separator)) throw IOException("آرشیو مسیر نامعتبر دارد")
            }
            root.mkdirs()
            for (e in entries) {
                val target = File(root, e.name).canonicalFile
                if (e.isDirectory) { target.mkdirs(); continue }
                target.parentFile.mkdirs()
                zf.getInputStream(e).use { input -> target.outputStream().use { input.copyTo(it) } }
            }
        }
        return root
    }
}
