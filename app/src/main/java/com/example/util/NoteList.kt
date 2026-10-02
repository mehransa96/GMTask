package com.example.util

import com.example.calendar.PersianText
import com.example.data.NoteEntity

enum class NoteSortOrder(val titleFa: String) {
    UPDATED("آخرین ویرایش"),
    DATE("تاریخ یادداشت"),
    TITLE("عنوان")
}

/** Filtering and ordering of the notes screen (shared by Android and Windows). */
object NoteList {

    fun build(notes: List<NoteEntity>, search: String, tag: String?, sort: NoteSortOrder): List<NoteEntity> {
        val filtered = notes.filter { note ->
            val matchesSearch = search.isBlank() ||
                PersianText.matchesSearch(note.title, search) ||
                PersianText.matchesSearch(note.content, search) ||
                PersianText.matchesSearch(note.dateJalali, search) ||
                PersianText.matchesSearch(note.tags, search)
            matchesSearch && (tag.isNullOrBlank() || Tags.has(note.tags, tag))
        }
        val order: Comparator<NoteEntity> = when (sort) {
            NoteSortOrder.UPDATED -> compareByDescending { it.updatedAt }
            NoteSortOrder.DATE -> compareByDescending<NoteEntity> { it.dateJalali }.thenByDescending { it.updatedAt }
            // Untitled notes last; Persian letter variants (ي/ی) sort together.
            NoteSortOrder.TITLE -> compareBy<NoteEntity> { it.title.isBlank() }
                .thenBy { PersianText.normalizeForSearch(it.title) }
                .thenByDescending { it.updatedAt }
        }
        // Pinned notes always come first, in the same order among themselves.
        return filtered.sortedWith(compareByDescending<NoteEntity> { it.isPinned }.then(order))
    }
}
