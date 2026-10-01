package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteChecklistTest {
    private val note = "خرید هفته\n- [ ] نان\n- [x] شیر\n* [X] میوه\n[ ] پنیر\n☐ چای\n☑ قند\nپایان"

    @Test
    fun itemsAndProgress() {
        val items = NoteChecklist.items(note)
        assertEquals(listOf("نان", "شیر", "میوه", "پنیر", "چای", "قند"), items.map { it.text })
        assertEquals(listOf(false, true, true, false, false, true), items.map { it.done })
        assertEquals(listOf(1, 2, 3, 4, 5, 6), items.map { it.lineIndex })
        assertEquals(3 to 6, NoteChecklist.progress(note))
        assertNull(NoteChecklist.progress("بدون فهرست"))
    }

    @Test
    fun toggleFlipsOnlyThatLine() {
        val once = NoteChecklist.toggle(note, 1)
        assertEquals("- [x] نان", once.lines()[1])
        assertEquals(note.lines().filterIndexed { i, _ -> i != 1 }, once.lines().filterIndexed { i, _ -> i != 1 })
        assertEquals(note, NoteChecklist.toggle(once, 1))
        assertEquals("* [ ] میوه", NoteChecklist.toggle(note, 3).lines()[3])
        assertEquals("☑ چای", NoteChecklist.toggle(note, 5).lines()[5])
        // Not an item, or out of range: unchanged.
        assertEquals(note, NoteChecklist.toggle(note, 0))
        assertEquals(note, NoteChecklist.toggle(note, 99))
    }

    @Test
    fun appendItemStartsANewLine() {
        assertEquals("- [ ] ", NoteChecklist.appendItem(""))
        assertEquals("متن\n- [ ] ", NoteChecklist.appendItem("متن"))
        assertEquals("متن\n- [ ] ", NoteChecklist.appendItem("متن\n"))
    }
}
