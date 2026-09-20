package com.example.data

import kotlinx.coroutines.flow.Flow

/**
 * مخزن مدیریت داده‌های یادداشت‌ها بر پایه Room
 */
class NoteRepository(private val noteDao: NoteDao) {

    val allNotes: Flow<List<NoteEntity>> = noteDao.getAllNotes()

    fun getPinnedNotes(): Flow<List<NoteEntity>> = noteDao.getPinnedNotes()

    fun getNotesByCategory(category: String): Flow<List<NoteEntity>> = noteDao.getNotesByCategory(category)

    fun searchNotes(query: String): Flow<List<NoteEntity>> = noteDao.searchNotes(query)

    suspend fun getNoteById(id: Long): NoteEntity? = noteDao.getNoteById(id)

    suspend fun getAllNotesSnapshot(): List<NoteEntity> = noteDao.getAllNotesSnapshot()

    suspend fun insertNote(note: NoteEntity): Long = noteDao.insertNote(note)

    suspend fun insertAll(notes: List<NoteEntity>) = noteDao.insertAll(notes)

    suspend fun updateNote(note: NoteEntity) = noteDao.updateNote(note)

    suspend fun deleteNote(note: NoteEntity) = noteDao.deleteNote(note)

    suspend fun deleteNoteById(id: Long) = noteDao.deleteNoteById(id)

    suspend fun getNotesCount(): Int = noteDao.getNotesCount()

    suspend fun clearAll() = noteDao.clearAll()
}
