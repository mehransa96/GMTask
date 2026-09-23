package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "", // Header / Subject of note
    val dateJalali: String, // YYYY/MM/DD
    val content: String,
    val tags: String = "", // Comma-separated tags, e.g. "کاری, ایده, مهم"
    val tagColorHex: String = "#3B82F6", // Tag / Note accent color hex
    val updatedAt: Long = System.currentTimeMillis()
)
