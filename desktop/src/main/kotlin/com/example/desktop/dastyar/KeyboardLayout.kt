package com.example.desktop.dastyar

/**
 * «اصلاح زبان متن»: re-types text as if the other keyboard layout had been active, so
 * "sghl" typed on the English layout becomes "سلام" and "ضصث" typed on the Persian layout
 * becomes "qwe". Ported from Dastyar's textutil.js (Persian Standard ISIRI 9147 and the legacy
 * Windows "Persian" layout).
 */
object KeyboardLayout {
    enum class Variant(val id: String, val title: String) {
        STANDARD("standard", "فارسی استاندارد"),
        LEGACY("legacy", "فارسی قدیمی ویندوز");

        companion object {
            fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: STANDARD
        }
    }

    enum class Direction { EN_TO_FA, FA_TO_EN }

    private val STD_LOWER = mapOf(
        'q' to "ض", 'w' to "ص", 'e' to "ث", 'r' to "ق", 't' to "ف", 'y' to "غ", 'u' to "ع", 'i' to "ه", 'o' to "خ", 'p' to "ح", '[' to "ج", ']' to "چ",
        'a' to "ش", 's' to "س", 'd' to "ی", 'f' to "ب", 'g' to "ل", 'h' to "ا", 'j' to "ت", 'k' to "ن", 'l' to "م", ';' to "ک", '\'' to "گ", '\\' to "\\",
        'z' to "ظ", 'x' to "ط", 'c' to "ز", 'v' to "ر", 'b' to "ذ", 'n' to "د", 'm' to "پ", ',' to "و", '.' to ".", '/' to "/", '`' to "‍"
    )
    private val STD_UPPER = mapOf(
        'Q' to "ْ", 'W' to "ٌ", 'E' to "ٍ", 'R' to "ً", 'T' to "ُ", 'Y' to "ِ", 'U' to "َ", 'I' to "ّ", 'O' to "]", 'P' to "[", '{' to "}", '}' to "{",
        'A' to "ؤ", 'S' to "ئ", 'D' to "ي", 'F' to "إ", 'G' to "أ", 'H' to "آ", 'J' to "ة", 'K' to "»", 'L' to "«", ':' to ":", '"' to "؛", '|' to "|",
        'Z' to "ك", 'X' to "ٓ", 'C' to "ژ", 'V' to "ٰ", 'B' to "‌", 'N' to "ٔ", 'M' to "ء", '<' to ">", '>' to "<", '?' to "؟"
    )
    private val LEGACY_OVERRIDES = mapOf('m' to "ئ", '\\' to "پ", 'C' to "ژ", 'H' to "آ")

    private class Maps(val enToFa: Map<Char, String>, val faToEn: Map<String, String>)

    private val maps: Map<Variant, Maps> = Variant.entries.associateWith { build(it) }

    private fun build(variant: Variant): Maps {
        val enToFa = LinkedHashMap<Char, String>().apply {
            putAll(STD_LOWER); putAll(STD_UPPER)
            if (variant == Variant.LEGACY) putAll(LEGACY_OVERRIDES)
        }
        val faToEn = HashMap<String, String>()
        for ((en, fa) in enToFa) {
            if (en.toString() == fa) continue
            // A lower-case key wins over the shifted one that types the same character.
            if (fa !in faToEn || en == en.lowercaseChar()) faToEn[fa] = en.toString()
        }
        // Characters that may come from either layout or from Arabic keyboards.
        faToEn["پ"] = "m"; faToEn["ك"] = ";"; faToEn["ي"] = "d"; faToEn["،"] = ","
        if (variant == Variant.LEGACY) faToEn["ئ"] = "m"
        return Maps(enToFa, faToEn)
    }

    private fun isPersian(c: Char) = c in '؀'..'ۿ' || c in 'ﭐ'..'﷿' || c in 'ﹰ'..'﻿'
    private fun isLatin(c: Char) = c in 'a'..'z' || c in 'A'..'Z'

    /** Which way to convert: the script with more letters in [text] is the "wrong" one. */
    fun detectDirection(text: String): Direction? {
        val fa = text.count(::isPersian)
        val en = text.count(::isLatin)
        if (fa == 0 && en == 0) return null
        return if (fa > en) Direction.FA_TO_EN else Direction.EN_TO_FA
    }

    fun fix(text: String, variant: Variant = Variant.STANDARD, direction: Direction? = null): String {
        val dir = direction ?: detectDirection(text) ?: return text
        val m = maps.getValue(variant)
        val out = StringBuilder(text.length)
        for (ch in text) {
            if (dir == Direction.EN_TO_FA) {
                val mapped = m.enToFa[ch]
                    // Caps Lock: an upper-case letter with no shifted meaning types its lower-case key.
                    ?: if (ch in 'A'..'Z') m.enToFa[ch.lowercaseChar()] else null
                out.append(mapped ?: ch)
            } else {
                out.append(m.faToEn[ch.toString()] ?: ch)
            }
        }
        return out.toString()
    }
}
