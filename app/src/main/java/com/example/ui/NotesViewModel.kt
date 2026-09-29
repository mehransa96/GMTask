package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.NoteEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Notes screen: list, search, tag filter, grid columns and note CRUD. */
class NotesViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer.from(application)
    private val repository = container.taskRepository
    private val preferences = container.preferences

    val allNotes: StateFlow<List<NoteEntity>> = repository.getAllNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val noteColumnCount: StateFlow<Int> = preferences.noteColumnCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 2)

    private val _noteSearchQuery = MutableStateFlow("")
    val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

    private val _noteSelectedTag = MutableStateFlow<String?>(null)
    val noteSelectedTag: StateFlow<String?> = _noteSelectedTag.asStateFlow()

    fun setNoteSearchQuery(query: String) {
        _noteSearchQuery.value = query
    }

    fun setNoteSelectedTag(tag: String?) {
        _noteSelectedTag.value = tag
    }

    fun setNoteColumnCount(count: Int) {
        viewModelScope.launch { preferences.setNoteColumnCount(count) }
    }

    /** Saves [note]; an existing note emptied of title and content is deleted. */
    fun saveNote(note: NoteEntity) {
        viewModelScope.launch {
            if (note.content.isBlank() && note.title.isBlank()) {
                if (note.id != 0L) repository.deleteNote(note)
            } else {
                repository.saveNote(note)
            }
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { repository.deleteNote(note) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
