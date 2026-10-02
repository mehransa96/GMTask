package com.example.util

import com.example.calendar.PersianText

/**
 * The small Markdown subset that AI providers put in chat replies, parsed into lines of styled
 * spans so the chat can show **bold**, *italic*, `code`, headings and lists instead of the raw
 * asterisks. Pure Kotlin (no Compose) so it is unit-tested and shared.
 */
object ChatMarkdown {

    enum class Kind { PARAGRAPH, HEADING, BULLET, NUMBERED, BLANK }

    data class Span(val text: String, val bold: Boolean = false, val italic: Boolean = false, val code: Boolean = false)

    /** One rendered line. [marker] is "•" for bullets or "۱." for numbered items. */
    data class Line(val kind: Kind, val spans: List<Span>, val marker: String = "") {
        val plainText: String get() = spans.joinToString("") { it.text }
    }

    private val HEADING = Regex("""^\s{0,3}#{1,6}\s+(.*)$""")
    private val BULLET = Regex("""^\s*[-*•]\s+(.*)$""")
    private val NUMBERED = Regex("""^\s*([0-9۰-۹]{1,3})[.)]\s+(.*)$""")
    private val RULE = Regex("""^\s*([-*_])(\s*\1){2,}\s*$""")

    /**
     * Parses [text]. With [persianDigits], digits outside `code` become Persian so a reply reads
     * like the rest of the Persian UI (times, counts, dates).
     */
    fun parse(text: String, persianDigits: Boolean = false): List<Line> {
        val lines = text.replace("\r\n", "\n").split('\n').map { raw ->
            when {
                raw.isBlank() -> Line(Kind.BLANK, emptyList())
                RULE.matches(raw) -> Line(Kind.BLANK, emptyList())
                else -> HEADING.matchEntire(raw)?.let { Line(Kind.HEADING, inline(it.groupValues[1].trimEnd('#', ' '), persianDigits)) }
                    ?: BULLET.matchEntire(raw)?.let { Line(Kind.BULLET, inline(it.groupValues[1], persianDigits), "•") }
                    ?: NUMBERED.matchEntire(raw)?.let {
                        val number = it.groupValues[1]
                        Line(Kind.NUMBERED, inline(it.groupValues[2], persianDigits), (if (persianDigits) PersianText.toPersianDigits(number) else number) + ".")
                    }
                    ?: Line(Kind.PARAGRAPH, inline(raw.trim(), persianDigits))
            }
        }
        // Collapse runs of blank lines and drop leading/trailing ones.
        val out = ArrayList<Line>(lines.size)
        for (line in lines) {
            if (line.kind == Kind.BLANK && (out.isEmpty() || out.last().kind == Kind.BLANK)) continue
            out += line
        }
        while (out.isNotEmpty() && out.last().kind == Kind.BLANK) out.removeAt(out.lastIndex)
        return out
    }

    /** The text without any Markdown, e.g. for copying or notifications. */
    fun toPlainText(text: String): String = parse(text).joinToString("\n") { line ->
        when (line.kind) {
            Kind.BLANK -> ""
            Kind.BULLET, Kind.NUMBERED -> "${line.marker} ${line.plainText}"
            else -> line.plainText
        }
    }

    /** Inline styles: `code`, **bold** / __bold__, *italic*. Unmatched markers stay as text. */
    internal fun inline(text: String, persianDigits: Boolean): List<Span> {
        val spans = ArrayList<Span>()
        val buffer = StringBuilder()
        var bold = false
        var italic = false
        var i = 0

        fun flush() {
            if (buffer.isEmpty()) return
            val t = buffer.toString()
            spans += Span(if (persianDigits) PersianText.toPersianDigits(t) else t, bold = bold, italic = italic)
            buffer.clear()
        }

        while (i < text.length) {
            val c = text[i]
            when {
                c == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        flush()
                        spans += Span(text.substring(i + 1, end), bold = bold, italic = italic, code = true)
                        i = end + 1
                    } else {
                        buffer.append(c); i++
                    }
                }
                (c == '*' || c == '_') && i + 1 < text.length && text[i + 1] == c -> {
                    val marker = "$c$c"
                    // Only open when a closing marker follows; otherwise keep the characters.
                    if (bold || text.indexOf(marker, i + 2) > i + 2) {
                        flush(); bold = !bold
                    } else {
                        buffer.append(marker)
                    }
                    i += 2
                }
                c == '*' -> {
                    val closes = text.indexOf('*', i + 1)
                    val opensWord = i + 1 < text.length && !text[i + 1].isWhitespace()
                    if (italic || (opensWord && closes > i + 1)) {
                        flush(); italic = !italic
                    } else {
                        buffer.append(c)
                    }
                    i++
                }
                else -> { buffer.append(c); i++ }
            }
        }
        flush()
        return mergeAdjacent(spans)
    }

    private fun mergeAdjacent(spans: List<Span>): List<Span> {
        val out = ArrayList<Span>(spans.size)
        for (s in spans) {
            if (s.text.isEmpty()) continue
            val last = out.lastOrNull()
            if (last != null && last.bold == s.bold && last.italic == s.italic && last.code == s.code) {
                out[out.lastIndex] = last.copy(text = last.text + s.text)
            } else {
                out += s
            }
        }
        return out
    }
}
