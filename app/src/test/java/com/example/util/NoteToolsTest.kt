package com.example.util

import com.example.data.NoteEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteToolsTest {
    private val note = NoteEntity(
        id = 3,
        title = "جلسه بودجه",
        dateJalali = "1405/07/10",
        content = "نکات جلسه\n- [x] تایید بودجه\n- [ ] ارسال صورت‌جلسه\n- [ ]  \n☐ تماس با مالی",
        tags = "جلسه, کاری",
        isPinned = true,
        isDirty = false
    )

    @Test
    fun openChecklistItemsBecomeTasksOnTheNotesDay() {
        val tasks = NoteTools.toTasks(note, now = 9L)
        assertEquals(listOf("ارسال صورت‌جلسه", "تماس با مالی"), tasks.map { it.title })
        assertTrue(tasks.all { it.dueDateJalali == "1405/07/10" && it.tags == "جلسه, کاری" && !it.isCompleted })
    }

    @Test
    fun aNoteWithoutOpenItemsBecomesOneTask() {
        val plain = note.copy(content = "متن کامل یادداشت")
        val tasks = NoteTools.toTasks(plain)
        assertEquals(1, tasks.size)
        assertEquals("جلسه بودجه", tasks[0].title)
        assertEquals("متن کامل یادداشت", tasks[0].description)
        // Untitled: the first line is the title.
        assertEquals("خط اول", NoteTools.toTasks(plain.copy(title = "", content = "\nخط اول\nخط دوم"))[0].title)
        assertEquals(emptyList<Any>(), NoteTools.toTasks(plain.copy(title = "", content = "  ")))
    }

    @Test
    fun countsWordsAndCharacters() {
        assertEquals(3 to 13, NoteTools.counts("سلام دنیای  خوب\n- "))
        assertEquals(0 to 0, NoteTools.counts(""))
    }

    @Test
    fun duplicateAndShare() {
        val copy = NoteTools.duplicate(note, now = 5L)
        assertEquals(0L, copy.id)
        assertNotEquals(note.syncId, copy.syncId)
        assertEquals("جلسه بودجه (کپی)", copy.title)
        assertEquals(false, copy.isPinned)
        assertEquals(true, copy.isDirty)

        val text = NoteTools.shareText(note)
        assertTrue(text, text.startsWith("📝 جلسه بودجه"))
        assertTrue(text, text.contains("#جلسه #کاری"))
        assertTrue(text, text.contains("☑ تایید بودجه"))
        assertTrue(text, text.contains("☐ ارسال صورت‌جلسه"))
    }

    @Test
    fun assistantReplyBecomesAPlainNote() {
        val reply = "## برنامه امروز\n- **جلسه** ساعت ۱۰\n- خرید"
        val n = NoteTools.fromAssistantReply(reply, com.example.calendar.JalaliDate(1405, 7, 10), now = 3L)
        assertEquals("برنامه امروز", n.title)
        assertEquals("1405/07/10", n.dateJalali)
        assertEquals("دستیار", n.tags)
        assertTrue(n.content, !n.content.contains("**") && n.content.contains("جلسه ساعت ۱۰"))
        val long = NoteTools.fromAssistantReply("ا".repeat(80), com.example.calendar.JalaliDate(1405, 7, 10))
        assertEquals(58, long.title.length)
    }

    @Test
    fun templatesHaveUniqueKeysAndContent() {
        assertEquals(NoteTools.TEMPLATES.size, NoteTools.TEMPLATES.map { it.key }.toSet().size)
        assertTrue(NoteTools.TEMPLATES.all { it.titleFa.isNotBlank() && it.content.isNotBlank() })
    }

    @Test
    fun exportAllPutsTheNewestDayFirst() {
        val older = note.copy(title = "قدیمی", dateJalali = "1405/07/01", content = "الف")
        val text = NoteTools.exportAll(listOf(older, note))
        assertTrue(text, text.indexOf("جلسه بودجه") < text.indexOf("قدیمی"))
        assertTrue(text, text.contains("— — —"))
    }

    @Test
    fun exportKeepsTheUsersOwnDigits() {
        val n = NoteEntity(title = "قسط ۳", dateJalali = "1405/07/13", content = "مبلغ 1500 و ۲۵۰۰ تومان")
        val text = NoteTools.shareText(n)
        assertTrue(text, text.contains("📝 قسط ۳"))
        assertTrue(text, text.contains("مبلغ 1500 و ۲۵۰۰ تومان"))
    }

    @Test
    fun fileNamesAreSafeAndDated() {
        val n = NoteEntity(title = "جلسه: بودجه/سال?", dateJalali = "1405/07/13", content = "")
        assertEquals("جلسه بودجه سال 1405-07-13.txt", NoteTools.fileName(n))
        val untitled = NoteEntity(title = "", dateJalali = "1405/07/13", content = "\n  خط اول\nخط دوم")
        assertEquals("خط اول 1405-07-13.txt", NoteTools.fileName(untitled))
        val empty = NoteEntity(title = "", dateJalali = "1405/07/13", content = "")
        assertEquals("یادداشت 1405-07-13.txt", NoteTools.fileName(empty))
        val long = NoteEntity(title = "الف".repeat(100), dateJalali = "1405/07/13", content = "")
        assertTrue(NoteTools.fileName(long).length <= 60 + " 1405-07-13.txt".length)
        assertEquals("GMTask notes 1405-07-13.txt", NoteTools.exportAllFileName(com.example.calendar.JalaliDate(1405, 7, 13)))
    }

    @Test
    fun longNotesAreKeptWholeUpToTheLimit() {
        val book = "یک متن بلند فارسی. ".repeat(20_000) // 380,000 characters
        val n = NoteEntity(title = "کتاب", dateJalali = "1405/07/13", content = book)
        assertEquals(book, NoteTools.withinLimit(n).content)
        assertTrue(NoteTools.shareText(n).endsWith(book.trim()))
        val tooLong = n.copy(content = "x".repeat(NoteTools.MAX_CONTENT_CHARS + 10))
        assertEquals(NoteTools.MAX_CONTENT_CHARS, NoteTools.withinLimit(tooLong).content.length)
        assertEquals(NoteTools.MAX_CONTENT_CHARS, NoteTools.limitInput(tooLong.content).length)
        assertTrue(NoteTools.nearLimit(tooLong.content))
        assertTrue(!NoteTools.nearLimit(book.take(1000)))
    }
}
