package com.example.sync

import com.example.data.NoteEntity
import com.example.util.NoteTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncLimitsTest {

    @Test
    fun noteSizeCountsUtf8Bytes() {
        val base = SyncLimits.noteBytes(NoteEntity(dateJalali = "", content = ""))
        assertEquals(base + 3, SyncLimits.noteBytes(NoteEntity(dateJalali = "", content = "abc")))
        assertEquals(base + 6, SyncLimits.noteBytes(NoteEntity(dateJalali = "", content = "سلام")) - 2)
        assertEquals(base + 4, SyncLimits.noteBytes(NoteEntity(dateJalali = "", content = "😀")))
    }

    @Test
    fun aFullLengthPersianNoteFitsInOneCloudDocument() {
        val note = NoteEntity(dateJalali = "1405/07/13", content = "ب".repeat(NoteTools.MAX_CONTENT_CHARS))
        assertTrue(SyncLimits.fitsInCloud(note))
        // Three-byte characters (e.g. Chinese) at full length are over the limit: kept on the device.
        assertFalse(SyncLimits.fitsInCloud(note.copy(content = "中".repeat(NoteTools.MAX_CONTENT_CHARS))))
    }

    @Test
    fun batchesRespectCountAndBytesAndSkipOversizedItems() {
        val sizes = listOf(10, 10, 10, 10, 10)
        assertEquals(listOf(listOf(10, 10), listOf(10, 10), listOf(10)), SyncLimits.batches(sizes, { it }, maxCount = 2, maxBytes = 1000, maxDocBytes = 100))
        assertEquals(listOf(listOf(10, 10, 10), listOf(10, 10)), SyncLimits.batches(sizes, { it }, maxCount = 10, maxBytes = 30, maxDocBytes = 100))
        assertEquals(listOf(listOf(5), listOf(90), listOf(5)), SyncLimits.batches(listOf(5, 500, 90, 5), { it }, maxCount = 10, maxBytes = 90, maxDocBytes = 100))
        assertTrue(SyncLimits.batches(emptyList<Int>(), { it }, maxCount = 10).isEmpty())
        // An item bigger than the byte budget but within the document limit still goes, alone.
        assertEquals(listOf(listOf(80), listOf(80)), SyncLimits.batches(listOf(80, 80), { it }, maxCount = 10, maxBytes = 50, maxDocBytes = 100))
    }
}
