package com.example.desktop

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException

/** An OS file lock in the data folder, held for the life of the process. */
object SingleInstance {
    private var channel: FileChannel? = null
    private var lock: FileLock? = null

    /** True if this process now owns [dataDir]; false if another running GMTask does. */
    @Synchronized
    fun acquire(dataDir: File): Boolean {
        if (lock != null) return true
        dataDir.mkdirs()
        val ch = RandomAccessFile(File(dataDir, "gmtask.lock"), "rw").channel
        val l = try { ch.tryLock() } catch (e: OverlappingFileLockException) { null }
        if (l == null) {
            ch.close()
            return false
        }
        channel = ch
        lock = l
        return true
    }

    @Synchronized
    fun release() {
        lock?.release(); channel?.close()
        lock = null; channel = null
    }
}
