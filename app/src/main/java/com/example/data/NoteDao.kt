package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM daily_notes ORDER BY updatedAt DESC")
    fun getAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM daily_notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesSync(): List<NoteEntity>

    @Query("SELECT * FROM daily_notes WHERE dateJalali = :date ORDER BY updatedAt DESC LIMIT 1")
    fun getNoteByDate(date: String): Flow<NoteEntity?>

    @Query("SELECT * FROM daily_notes WHERE dateJalali = :date ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getNoteByDateSync(date: String): NoteEntity?

    @Query("SELECT * FROM daily_notes WHERE dateJalali = :date")
    suspend fun getNotesByDateSync(date: String): List<NoteEntity>

    @Query("SELECT * FROM daily_notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Query("SELECT * FROM daily_notes WHERE syncId = :syncId LIMIT 1")
    suspend fun getNoteBySyncId(syncId: String): NoteEntity?

    @Query("SELECT * FROM daily_notes WHERE isDirty = 1")
    suspend fun getDirtyNotes(): List<NoteEntity>

    @Query("UPDATE daily_notes SET isDirty = 0 WHERE syncId = :syncId AND updatedAt = :updatedAt")
    suspend fun markClean(syncId: String, updatedAt: Long): Int

    @Query("UPDATE daily_notes SET isDirty = 1")
    suspend fun markAllDirty()

    @Query("SELECT COUNT(*) FROM daily_notes WHERE isDirty = 1")
    suspend fun countDirty(): Int

    /** Local wipe only (sign-out); does not create tombstones, so the cloud copy is untouched. */
    @Query("DELETE FROM daily_notes")
    suspend fun deleteAllNotes()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateNote(note: NoteEntity): Long

    @Delete
    suspend fun deleteNote(note: NoteEntity)

    @Query("DELETE FROM daily_notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)
}
