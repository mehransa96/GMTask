package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * دیتامدل یادداشت‌ها با قابلیت ذخیره‌سازی محلی ایمن، پین کردن، رنگ‌بندی و همگام‌سازی ابری
 */
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val category: String = "عمومی",
    val colorIndex: Int = 0, // 0: پیش‌فرض/زرد، 1: سبز نعنایی، 2: آبی آسمانی، 3: صورتی مرجانی، 4: بنفش یاسی، 5: نوک‌مدادی
    val isPinned: Boolean = false,
    val tags: String = "",
    val isCloudSynced: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
