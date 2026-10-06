package com.example.util

import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import java.util.UUID

/** Note actions shared by the phone and Windows apps: templates, tasks from a note, sharing. */
object NoteTools {

    /** A ready-made structure for a new note. */
    data class Template(val key: String, val titleFa: String, val noteTitle: String, val tags: String, val content: String)

    val TEMPLATES: List<Template> = listOf(
        Template(
            key = "meeting",
            titleFa = "صورت‌جلسه",
            noteTitle = "صورت‌جلسه",
            tags = "جلسه, کاری",
            content = "👥 حاضران:\n\n🎯 دستور جلسه:\n\n📝 تصمیمات:\n\n✅ اقدامات:\n- [ ] \n"
        ),
        Template(
            key = "journal",
            titleFa = "روزنوشت",
            noteTitle = "روزنوشت",
            tags = "شخصی",
            content = "🙏 سه چیزی که بابتشان سپاسگزارم:\n1. \n2. \n3. \n\n⭐ مهم‌ترین اتفاق امروز:\n\n💡 درسی که گرفتم:\n"
        ),
        Template(
            key = "idea",
            titleFa = "ایده",
            noteTitle = "ایده",
            tags = "ایده",
            content = "💡 ایده:\n\n🎯 مسئله‌ای که حل می‌کند:\n\n🧩 گام‌های بعدی:\n- [ ] \n"
        ),
        Template(
            key = "shopping",
            titleFa = "فهرست خرید",
            noteTitle = "فهرست خرید",
            tags = "خرید",
            content = "- [ ] \n"
        ),
        Template(
            key = "weekly",
            titleFa = "برنامه هفته",
            noteTitle = "برنامه هفته",
            tags = "برنامه‌ریزی",
            content = "🎯 سه هدف اصلی این هفته:\n- [ ] \n- [ ] \n- [ ] \n\n📌 کارهای مهم:\n\n📝 یادداشت:\n"
        )
    )

    /**
     * Longest note text, in characters (about 70,000 words, a 250-page book). It keeps every
     * note readable by the phone's database (which cannot read a row over 2 MB) and small enough
     * for one cloud document.
     */
    const val MAX_CONTENT_CHARS = 400_000

    /** [note] with its text cut to [MAX_CONTENT_CHARS]; the editors stop typing at the limit. */
    fun withinLimit(note: NoteEntity): NoteEntity =
        if (note.content.length <= MAX_CONTENT_CHARS) note else note.copy(content = note.content.take(MAX_CONTENT_CHARS))

    /** Text typed or pasted into a note editor, kept within [MAX_CONTENT_CHARS]. */
    fun limitInput(text: String): String = if (text.length <= MAX_CONTENT_CHARS) text else text.take(MAX_CONTENT_CHARS)

    /** True when the editor should show how close the text is to [MAX_CONTENT_CHARS]. */
    fun nearLimit(text: String): Boolean = text.length >= MAX_CONTENT_CHARS * 9 / 10

    /** Words and characters (spaces excluded) of a note's text. */
    fun counts(content: String): Pair<Int, Int> {
        val words = content.split(Regex("\\s+")).count { word -> word.any { it.isLetterOrDigit() } }
        val chars = content.count { !it.isWhitespace() }
        return words to chars
    }

    /**
     * Tasks for a note on its own day: one per open checklist item, or — for a note without an
     * open item — one titled after the note, with the note's text as the description.
     */
    fun toTasks(note: NoteEntity, now: Long = System.currentTimeMillis()): List<TaskEntity> {
        val tags = Tags.format(Tags.parse(note.tags))
        val open = NoteChecklist.items(note.content).filter { !it.done && it.text.isNotBlank() }
        fun task(title: String, description: String) = TaskEntity(
            title = title.trim().take(200),
            description = description,
            dueDateJalali = note.dateJalali,
            tags = tags,
            createdAt = now,
            updatedAt = now
        )
        if (open.isNotEmpty()) return open.map { task(it.text, "") }
        val title = note.title.ifBlank { note.content.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }
        if (title.isBlank()) return emptyList()
        return listOf(task(title, if (note.title.isBlank()) "" else note.content.trim()))
    }

    /** An assistant reply kept as a note on [date]: plain text, titled by its first line. */
    fun fromAssistantReply(reply: String, date: JalaliDate, now: Long = System.currentTimeMillis()): NoteEntity {
        val plain = ChatMarkdown.toPlainText(reply).trim()
        val firstLine = plain.lineSequence().map { it.trim().trimStart('•', '-', ' ') }.firstOrNull { it.isNotBlank() }.orEmpty()
        val title = if (firstLine.length > 60) firstLine.take(57).trimEnd() + "…" else firstLine
        return NoteEntity(
            title = title.ifBlank { "پاسخ دستیار" },
            dateJalali = date.formatNumeric(false),
            content = plain,
            tags = "دستیار",
            updatedAt = now
        )
    }

    /** A new copy of [note] for the same day. */
    fun duplicate(note: NoteEntity, now: Long = System.currentTimeMillis()): NoteEntity = note.copy(
        id = 0,
        title = note.title.ifBlank { "یادداشت" } + TaskActions.COPY_SUFFIX,
        isPinned = false,
        updatedAt = now,
        isDirty = true,
        syncId = UUID.randomUUID().toString()
    )

    /** Every note as one readable text (newest day first), e.g. to keep a copy elsewhere. */
    fun exportAll(notes: List<NoteEntity>): String =
        notes.sortedWith(compareByDescending<NoteEntity> { it.dateJalali }.thenByDescending { it.updatedAt })
            .joinToString("\n\n— — —\n\n") { shareText(it) }

    /**
     * The note as readable text for sharing and text files. The user's own title and text are
     * kept exactly as written (no digit conversion); only the date line follows the display
     * setting.
     */
    fun shareText(note: NoteEntity): String = buildString {
        if (note.title.isNotBlank()) appendLine("📝 " + note.title)
        JalaliDate.parse(note.dateJalali)?.let { appendLine("📅 " + it.formatDetailed()) }
        val tags = Tags.parse(note.tags)
        if (tags.isNotEmpty()) appendLine(tags.joinToString(" ") { "#" + it.replace(' ', '_') })
        appendLine()
        val checklist = NoteChecklist.items(note.content).associateBy { it.lineIndex }
        note.content.trim('\n').lines().forEachIndexed { index, line ->
            val item = checklist[index]
            appendLine(if (item != null) (if (item.done) "☑ " else "☐ ") + item.text else line)
        }
    }.trim()

    /**
     * A file name for a note's text file: the title (or first words) with characters that file
     * systems reject removed, plus the date, e.g. "جلسه بودجه 1405-07-13.txt".
     */
    fun fileName(note: NoteEntity): String {
        val base = note.title.ifBlank { note.content.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }
            .replace(Regex("""[\\/:*?"<>|\n\r\t]"""), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(60)
            .ifBlank { "یادداشت" }
        return "$base ${note.dateJalali.replace('/', '-')}.txt"
    }

    /** The file name for all notes exported at once, e.g. "GMTask notes 1405-07-13.txt". */
    fun exportAllFileName(today: JalaliDate): String = "GMTask notes ${today.formatNumeric(false).replace('/', '-')}.txt"
}
