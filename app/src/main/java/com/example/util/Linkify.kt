package com.example.util

import com.example.calendar.PersianText

/**
 * Finds web links, e-mail addresses and phone numbers in free text (task descriptions, notes) so
 * they can be tapped. Persian digits in phone numbers are accepted; targets use Latin digits.
 */
object Linkify {

    enum class Kind { URL, EMAIL, PHONE }

    /** [start] until [end] (exclusive) in the original text, and the URI to open. */
    data class Link(val start: Int, val end: Int, val target: String, val kind: Kind)

    private val URL = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"'«»،]+""")
    private val EMAIL = Regex("""(?i)\b[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}\b""")
    // Iranian mobile and landline numbers: 09xx…, +98…, 0098…, 021…; spaces or dashes allowed.
    private val PHONE = Regex("""(?<![\d۰-۹])(?:\+98|0098|0|۰)[\d۰-۹](?:[\s-]?[\d۰-۹]){8,10}(?![\d۰-۹])""")
    private val TRAILING = charArrayOf('.', ',', '!', '?', ')', ']', '؟', '!', ':', ';')

    fun find(text: String): List<Link> {
        val links = mutableListOf<Link>()
        fun free(start: Int, end: Int) = links.none { start < it.end && it.start < end }
        // E-mail first: its domain ("team@www.example.com") must not become a web link.
        for (m in EMAIL.findAll(text)) {
            links += Link(m.range.first, m.range.last + 1, "mailto:${m.value}", Kind.EMAIL)
        }
        for (m in URL.findAll(text)) {
            var end = m.range.last + 1
            while (end > m.range.first && text[end - 1] in TRAILING) end--
            if (!free(m.range.first, end)) continue
            val raw = text.substring(m.range.first, end)
            val target = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
            links += Link(m.range.first, end, target, Kind.URL)
        }
        for (m in PHONE.findAll(text)) {
            if (!free(m.range.first, m.range.last + 1)) continue
            val digits = PersianText.toLatinDigits(m.value).filter { it.isDigit() || it == '+' }
            links += Link(m.range.first, m.range.last + 1, "tel:$digits", Kind.PHONE)
        }
        return links.sortedBy { it.start }
    }
}
