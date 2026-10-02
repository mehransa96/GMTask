package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "daily_notes",
    indices = [
        Index(value = ["syncId"], unique = true),
        Index(value = ["dateJalali"])
    ]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "", // Header / Subject of note
    val dateJalali: String, // YYYY/MM/DD
    val content: String,
    val tags: String = "", // Comma-separated tags, e.g. "کاری, ایده, مهم"
    val tagColorHex: String = "#3B82F6", // Tag / Note accent color hex
    val updatedAt: Long = System.currentTimeMillis(),
    /** Globally unique, device independent identity used for cloud sync. */
    @ColumnInfo(defaultValue = "")
    val syncId: String = UUID.randomUUID().toString(),
    /** True while the row has local changes that have not been uploaded yet. */
    @ColumnInfo(defaultValue = "1")
    val isDirty: Boolean = true,
    /** Pinned notes are listed first. */
    @ColumnInfo(defaultValue = "0")
    val isPinned: Boolean = false
)
