package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dateJalali: String, // YYYY/MM/DD
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)
