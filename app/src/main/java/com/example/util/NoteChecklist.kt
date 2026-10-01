package com.example.util

/**
 * Checklists inside a note's plain text: a line `- [ ] item` is an open item and `- [x] item` a
 * done one (also `* [ ]`, `[ ]` and `☐` / `☑`). The text stays the source of truth, so a
 * checklist syncs, backs up and shows on Windows like any other note content.
 */
object NoteChecklist {

    data class Item(val lineIndex: Int, val text: String, val done: Boolean)

    private val ITEM = Regex("""^(\s*)(?:[-*]\s+)?\[([ xX])\]\s?(.*)$""")
    private val BOX = Regex("""^(\s*)([☐☑✅])\s?(.*)$""")

    fun items(content: String): List<Item> = content.lines().mapIndexedNotNull { index, line ->
        ITEM.matchEntire(line)?.let { Item(index, it.groupValues[3], it.groupValues[2] != " ") }
            ?: BOX.matchEntire(line)?.let { Item(index, it.groupValues[3], it.groupValues[2] != "☐") }
    }

    /** (done, total), or null when the note has no checklist. */
    fun progress(content: String): Pair<Int, Int>? =
        items(content).takeIf { it.isNotEmpty() }?.let { list -> list.count { it.done } to list.size }

    /** Flips the item on [lineIndex]; any other line, or a line that is not an item, is unchanged. */
    fun toggle(content: String, lineIndex: Int): String {
        val lines = content.lines().toMutableList()
        val line = lines.getOrNull(lineIndex) ?: return content
        lines[lineIndex] = ITEM.matchEntire(line)?.let { m ->
            val mark = if (m.groupValues[2] == " ") "x" else " "
            line.replaceRange(m.groups[2]!!.range, mark)
        } ?: BOX.matchEntire(line)?.let { m ->
            val mark = if (m.groupValues[2] == "☐") "☑" else "☐"
            line.replaceRange(m.groups[2]!!.range, mark)
        } ?: return content
        return lines.joinToString("\n")
    }

    /** The content with an empty item appended on its own line (for the editor's button). */
    fun appendItem(content: String): String = when {
        content.isEmpty() -> "- [ ] "
        content.endsWith("\n") -> "$content- [ ] "
        else -> "$content\n- [ ] "
    }
}
