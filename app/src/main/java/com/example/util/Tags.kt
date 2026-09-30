package com.example.util

import com.example.calendar.PersianText

/**
 * Free-form tags as stored on notes and tasks: one comma-separated string ("کاری, ایده").
 * Parsing is lenient (Persian comma, stray '#', extra spaces, duplicates) and matching ignores
 * Arabic/Persian letter variants and case, so "#كاري" and "کاری" are the same tag.
 */
object Tags {
    private val SEPARATORS = Regex("[,،;\\n]+")

    fun parse(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val seen = HashSet<String>()
        return raw.split(SEPARATORS)
            .map { it.trim().trimStart('#').trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() && seen.add(key(it)) }
    }

    fun format(tags: List<String>): String = parse(tags.joinToString(",")).joinToString(", ")

    /** Canonical form used for comparisons. */
    fun key(tag: String): String = PersianText.normalizeForSearch(tag.trim().trimStart('#'))

    fun has(raw: String?, tag: String): Boolean {
        val k = key(tag)
        return parse(raw).any { key(it) == k }
    }

    /** Every tag in use with the number of items carrying it, most used first. */
    fun counts(raws: List<String>): List<Pair<String, Int>> {
        val display = LinkedHashMap<String, String>()
        val count = HashMap<String, Int>()
        for (raw in raws) for (tag in parse(raw)) {
            val k = key(tag)
            display.putIfAbsent(k, tag)
            count[k] = (count[k] ?: 0) + 1
        }
        return display.map { (k, name) -> name to count.getValue(k) }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
    }
}
