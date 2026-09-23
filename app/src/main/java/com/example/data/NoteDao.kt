package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM daily_notes ORDER BY updatedAt DESC")
    fun getAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM daily_notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesSync(): List<NoteEntity>

    @Query("SELECT * FROM daily_notes WHERE dateJalali = :date LIMIT 1")
    fun getNoteByDate(date: String): Flow<NoteEntity?>

    @Query("SELECT * FROM daily_notes WHERE dateJalali = :date LIMIT 1")
    suspend fun getNoteByDateSync(date: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateNote(note: NoteEntity)

    @Delete
    suspend fun deleteNote(note: NoteEntity)

    @Query("DELETE FROM daily_notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)

    @Query("DELETE FROM daily_notes WHERE dateJalali = :date")
    suspend fun deleteNoteByDate(date: String)
}
