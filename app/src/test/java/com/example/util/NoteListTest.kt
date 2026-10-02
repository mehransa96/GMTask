package com.example.util

import com.example.data.NoteEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteListTest {
    private fun n(title: String, date: String, updated: Long, pinned: Boolean = false, tags: String = "", content: String = "c") =
        NoteEntity(title = title, dateJalali = date, content = content, updatedAt = updated, isPinned = pinned, tags = tags)

    private val notes = listOf(
        n("بودجه", "1405/07/01", 10),
        n("ایده‌ها", "1405/07/05", 30, tags = "ایده"),
        n("", "1405/07/08", 20),
        n("کتاب", "1405/06/20", 5, pinned = true),
        n("آب", "1405/07/02", 40, pinned = true)
    )

    @Test
    fun pinnedFirstThenEachSortOrder() {
        fun titles(sort: NoteSortOrder) = NoteList.build(notes, "", null, sort).map { it.title }
        assertEquals(listOf("آب", "کتاب", "ایده‌ها", "", "بودجه"), titles(NoteSortOrder.UPDATED))
        assertEquals(listOf("آب", "کتاب", "", "ایده‌ها", "بودجه"), titles(NoteSortOrder.DATE))
        assertEquals(listOf("آب", "کتاب", "ایده‌ها", "بودجه", ""), titles(NoteSortOrder.TITLE))
    }

    @Test
    fun searchAndTagFilter() {
        assertEquals(listOf("ایده‌ها"), NoteList.build(notes, "", "#ایده", NoteSortOrder.UPDATED).map { it.title })
        assertEquals(listOf("کتاب"), NoteList.build(notes, "كتاب", null, NoteSortOrder.UPDATED).map { it.title })
        assertEquals(5, NoteList.build(notes, "  ", null, NoteSortOrder.UPDATED).size)
    }
}
