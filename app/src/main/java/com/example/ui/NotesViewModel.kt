package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.NoteEntity
import com.example.util.NoteChecklist
import com.example.util.NoteSortOrder
import kotlinx.coroutines.flow.map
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

    val noteSortOrder: StateFlow<NoteSortOrder> = preferences.noteSortOrder
        .map { name -> NoteSortOrder.entries.firstOrNull { it.name == name } ?: NoteSortOrder.UPDATED }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), NoteSortOrder.UPDATED)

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

    fun restoreNote(note: NoteEntity) {
        viewModelScope.launch { repository.restoreNote(note) }
    }

    fun setNoteSortOrder(order: NoteSortOrder) {
        viewModelScope.launch { preferences.setNoteSortOrder(order.name) }
    }

    fun togglePinned(note: NoteEntity) {
        viewModelScope.launch { repository.editNote(note) { it.copy(isPinned = !it.isPinned) } }
    }

    /** Ticks or unticks the checklist item on [lineIndex] of the note's text. */
    fun toggleChecklistItem(note: NoteEntity, lineIndex: Int) {
        viewModelScope.launch { repository.editNote(note) { it.copy(content = NoteChecklist.toggle(it.content, lineIndex)) } }
    }

    fun duplicateNote(note: NoteEntity) {
        viewModelScope.launch { repository.saveNote(com.example.util.NoteTools.duplicate(note)) }
    }

    /** Creates tasks from the note (see [com.example.util.NoteTools.toTasks]) and reports how many. */
    fun convertToTasks(note: NoteEntity, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val tasks = com.example.util.NoteTools.toTasks(note)
            tasks.forEach { repository.insertTask(it) }
            onDone(tasks.size)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
