package com.example.calendar

/**
 * Persian text helpers shared by date parsing, search and display.
 *
 * Persian text reaches the app from many keyboards (Persian, Arabic, English with
 * transliteration) and from AI output, so the same word may arrive with Arabic Yeh/Kaf,
 * Arabic-Indic digits, diacritics, Tatweel, or with/without a zero-width non-joiner (نیم‌فاصله).
 * [normalizeForSearch] folds all of these to one canonical form.
 */
object PersianText {

    const val ZWNJ = '‌'

    private const val PERSIAN_ZERO = '۰'
    private const val ARABIC_ZERO = '٠'

    /**
     * Whether numbers on screen use Persian digits (۱۲۳). Off by default: the app shows Latin
     * digits (123) unless the user turns «ارقام فارسی» on in settings.
     */
    @Volatile
    @JvmStatic
    var usePersianDigits: Boolean = false

    /**
     * Digits for display, in the style chosen in settings: Persian when [usePersianDigits] is on,
     * otherwise Latin (Persian and Arabic-Indic digits are turned into Latin). Every number the
     * app shows goes through here.
     */
    fun toPersianDigits(input: String): String =
        if (usePersianDigits) persianDigitsAlways(input) else toLatinDigits(input)

    /** Latin digits as Persian digits, whatever the display setting. */
    fun persianDigitsAlways(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(if (ch in '0'..'9') PERSIAN_ZERO + (ch - '0') else ch)
        }
        return sb.toString()
    }

    /** Converts Persian (۰-۹) and Arabic-Indic (٠-٩) digits to ASCII digits. */
    fun toLatinDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(
                when (ch) {
                    in PERSIAN_ZERO..'۹' -> '0' + (ch - PERSIAN_ZERO)
                    in ARABIC_ZERO..'٩' -> '0' + (ch - ARABIC_ZERO)
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    /** Replaces Arabic code points that look identical to Persian ones with the Persian letters. */
    fun normalizeLetters(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                'ي', 'ى', 'ئ' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ۀ', 'ة' -> sb.append('ه')
                'أ', 'إ', 'ٱ' -> sb.append('ا')
                'ؤ' -> sb.append('و')
                'ـ' -> Unit // Tatweel (kashida) is purely decorative
                in 'ً'..'ٟ', 'ٰ' -> Unit // Harakat / diacritics
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Canonical form for matching: Persian letters, ASCII digits, lowercase Latin,
     * no ZWNJ / diacritics, and single spaces.
     */
    fun normalizeForSearch(input: String): String {
        val letters = normalizeLetters(toLatinDigits(input))
            .replace(ZWNJ, ' ')
            .replace('‏', ' ') // RLM
            .replace('‎', ' ') // LRM
            .lowercase()
        return WHITESPACE.replace(letters, " ").trim()
    }

    /**
     * True when [query] occurs in [text] after normalization. "می‌روم", "میروم" and "می روم"
     * all match each other because spacing around a half-space is ignored as a fallback.
     */
    fun matchesSearch(text: String, query: String): Boolean {
        val q = normalizeForSearch(query)
        if (q.isEmpty()) return true
        val t = normalizeForSearch(text)
        if (t.contains(q)) return true
        return t.replace(" ", "").contains(q.replace(" ", ""))
    }

    private val WHITESPACE = Regex("\\s+")
}
