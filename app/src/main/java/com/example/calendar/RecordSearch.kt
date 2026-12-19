package com.example.calendar

/** Compile once per list refresh. Phrases stay within one field. */
class RecordSearch(query: String) {
    private val terms = token.findAll(query).map {
        PersianText.normalizeForSearch(it.value.trim('"', '«', '»')).replace(" ", "")
    }.filter { it.isNotEmpty() }.distinct().toList()

    fun matches(vararg fields: String): Boolean {
        if (terms.isEmpty()) return true
        val remaining = terms.toMutableList()
        for (field in fields) {
            if (field.isBlank()) continue
            val text = PersianText.normalizeForSearch(field).replace(" ", "")
            remaining.removeAll { term -> text.contains(term) }
            if (remaining.isEmpty()) return true
        }
        return false
    }

    private companion object {
        val token = Regex(""""[^"]*"|«[^»]*»|[^\s"«»]+""")
    }
}
