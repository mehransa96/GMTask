package com.example.util

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Reads streams of unknown size without trusting them to be small. */
object BoundedRead {
    /** All bytes of [input], or null if it holds more than [maxBytes]. */
    fun readAtMost(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > maxBytes) return null
            out.write(buffer, 0, n)
        }
    }
}
