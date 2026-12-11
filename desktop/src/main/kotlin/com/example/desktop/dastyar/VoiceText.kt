package com.example.desktop.dastyar

/**
 * Text side of «تایپ با گفتار»: Persian normalisation, spoken numbers to digits, spoken
 * punctuation commands («علامت سوال» → ؟), and the two pieces that make incremental typing safe:
 * [WordStabilizer] (types a word only once the recogniser stops changing it) and [TextEmitter]
 * (turns committed words into the exact characters to type).
 */
object VoiceText {
    /** Arabic ي/ك to Persian ی/ک, one space between words. */
    fun normalize(text: String): String = text.replace('ي', 'ی').replace('ك', 'ک').replace(Regex("\\s+"), " ").trim()

    fun words(text: String): List<String> = text.split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun toPersianDigits(s: String): String = buildString(s.length) { s.forEach { c -> append(if (c in '0'..'9') '۰' + (c - '0') else c) } }

    // ----------------------------------------------------------------------- spoken numbers --

    private val ONES = mapOf("صفر" to 0L, "یک" to 1L, "یه" to 1L, "دو" to 2L, "سه" to 3L, "چهار" to 4L, "چار" to 4L, "پنج" to 5L, "شش" to 6L, "شیش" to 6L, "هفت" to 7L, "هشت" to 8L, "نه" to 9L)
    private val TEENS = mapOf(
        "ده" to 10L, "یازده" to 11L, "دوازده" to 12L, "سیزده" to 13L, "چهارده" to 14L, "پانزده" to 15L, "پونزده" to 15L, "شانزده" to 16L,
        "شونزده" to 16L, "هفده" to 17L, "هیفده" to 17L, "هجده" to 18L, "هیجده" to 18L, "نوزده" to 19L
    )
    private val TENS = mapOf("بیست" to 20L, "سی" to 30L, "چهل" to 40L, "پنجاه" to 50L, "شصت" to 60L, "هفتاد" to 70L, "هشتاد" to 80L, "نود" to 90L)
    private val HUNDREDS = mapOf(
        "صد" to 100L, "یکصد" to 100L, "دویست" to 200L, "سیصد" to 300L, "چهارصد" to 400L, "پانصد" to 500L, "پونصد" to 500L,
        "ششصد" to 600L, "شیشصد" to 600L, "هفتصد" to 700L, "هشتصد" to 800L, "نهصد" to 900L
    )
    private val SCALES = mapOf("هزار" to 1_000L, "میلیون" to 1_000_000L, "میلیارد" to 1_000_000_000L)
    /** Words that alone usually mean something else («نه» = no, «ده» = village, «یه» = a). */
    private val AMBIGUOUS = setOf("نه", "یه", "سی", "ده", "صد", "یک", "دو")

    private fun valueOf(w: String): Long? = ONES[w] ?: TEENS[w] ?: TENS[w] ?: HUNDREDS[w]
    fun isNumberWord(w: String) = valueOf(w) != null || w in SCALES

    /**
     * Replaces runs of number words with digits («بیست و پنج» → 25). A single ambiguous word is
     * left as a word; it only becomes a digit inside a longer number.
     */
    fun spokenNumbersToDigits(words: List<String>, persianDigits: Boolean): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < words.size) {
            if (!isNumberWord(words[i])) { out += words[i]; i++; continue }
            var j = i
            var total = 0L
            var cur = 0L
            var used = 0
            while (j < words.size) {
                val w = words[j]
                if (w == "و" && used > 0 && j + 1 < words.size && isNumberWord(words[j + 1])) { j++; continue }
                if (!isNumberWord(w)) break
                val scale = SCALES[w]
                if (scale != null) { total += (if (cur == 0L) 1L else cur) * scale; cur = 0 } else cur += valueOf(w)!!
                used++; j++
            }
            total += cur
            if (used == 1 && words[i] in AMBIGUOUS) { out += words[i]; i++; continue }
            out += if (persianDigits) toPersianDigits(total.toString()) else total.toString()
            i = j
        }
        return out
    }

    // ------------------------------------------------------------------ punctuation commands --

    /** Spoken commands, longest first where one is the start of another. */
    val PUNCT_COMMANDS: List<Pair<List<String>, String>> = listOf(
        listOf("علامت", "سوال") to "؟", listOf("علامت", "سؤال") to "؟", listOf("علامت", "تعجب") to "!",
        listOf("دو", "نقطه") to ":", listOf("نقطه", "ویرگول") to "؛", listOf("خط", "جدید") to "\n", listOf("سر", "خط") to "\n",
        listOf("باز", "کردن", "پرانتز") to "(", listOf("بستن", "پرانتز") to ")", listOf("پرانتز", "باز") to "(", listOf("پرانتز", "بسته") to ")",
        listOf("ویرگول") to "،", listOf("کاما") to "،", listOf("نقطه") to ".", listOf("خط", "تیره") to "-"
    )

    /** True if [words] is the beginning (not the whole) of some command. */
    fun isCommandPrefix(words: List<String>) =
        PUNCT_COMMANDS.any { (cmd, _) -> cmd.size > words.size && words.indices.all { cmd[it] == words[it] } }

    sealed interface Token
    data class Word(val text: String) : Token
    data class Punct(val symbol: String) : Token

    fun applyPunctuation(words: List<String>): List<Token> {
        val out = ArrayList<Token>()
        var i = 0
        outer@ while (i < words.size) {
            for ((cmd, sym) in PUNCT_COMMANDS) {
                if (cmd.indices.all { i + it < words.size && words[i + it] == cmd[it] }) { out += Punct(sym); i += cmd.size; continue@outer }
            }
            out += Word(words[i]); i++
        }
        return out
    }
}

/**
 * Turns committed words into the characters to type, applying punctuation commands and spoken
 * numbers. Words that may be the start of a longer command or number are held back until the
 * next words arrive (or [flush]).
 */
class TextEmitter(private val punctuation: Boolean = true, private val persianDigits: Boolean = true) {
    private var pending = ArrayList<String>()
    private var needSpace = false

    private fun render(tokens: List<VoiceText.Token>): String = buildString {
        for (t in tokens) when (t) {
            is VoiceText.Punct -> { append(t.symbol); needSpace = t.symbol != "\n" && t.symbol != "(" }
            is VoiceText.Word -> { if (needSpace) append(' '); append(t.text); needSpace = true }
        }
    }

    private fun process(words: List<String>): List<VoiceText.Token> {
        val toks = if (punctuation) VoiceText.applyPunctuation(words) else words.map { VoiceText.Word(it) }
        val res = ArrayList<VoiceText.Token>()
        val run = ArrayList<String>()
        fun flushRun() {
            if (run.isNotEmpty()) { VoiceText.spokenNumbersToDigits(run, persianDigits).forEach { res += VoiceText.Word(it) }; run.clear() }
        }
        for (t in toks) if (t is VoiceText.Word) run += t.text else { flushRun(); res += t }
        flushRun()
        return if (persianDigits) res.map { if (it is VoiceText.Word) VoiceText.Word(VoiceText.toPersianDigits(it.text)) else it } else res
    }

    private fun holdCount(): Int {
        val p = pending
        var k = p.size
        while (k > 0 && (VoiceText.isNumberWord(p[k - 1]) || (p[k - 1] == "و" && k - 2 >= 0 && VoiceText.isNumberWord(p[k - 2])))) k--
        if (k < p.size && p[k] == "و") k++
        var hold = p.size - k
        if (punctuation) {
            for (n in 1..minOf(3, p.size)) if (VoiceText.isCommandPrefix(p.subList(p.size - n, p.size))) hold = maxOf(hold, n)
        }
        return hold
    }

    /** Adds newly committed words; returns the text that can be typed now. */
    fun push(words: List<String>): String {
        pending.addAll(words)
        val hold = holdCount()
        val ready = pending.subList(0, pending.size - hold).toList()
        pending = ArrayList(pending.subList(pending.size - hold, pending.size))
        return if (ready.isEmpty()) "" else render(process(ready))
    }

    /** Everything still held back. */
    fun flush(): String {
        val words = pending
        pending = ArrayList()
        return if (words.isEmpty()) "" else render(process(words))
    }
}

/**
 * Commits words that stayed the same over [stability] consecutive hypotheses. The last word stays
 * open (it may still be growing) and a committed word is never taken back, so nothing is erased
 * with Backspace in the user's program.
 */
class WordStabilizer(stability: Int = 2) {
    private val stability = maxOf(1, stability)
    private val history = ArrayDeque<List<String>>()
    private var committed = 0

    fun reset() { history.clear(); committed = 0 }

    fun update(hypothesis: String): List<String> {
        val words = VoiceText.words(hypothesis)
        history.addLast(words)
        if (history.size > stability) history.removeFirst()
        if (history.size < stability) return emptyList()
        val n = maxOf(0, history.minOf { it.size } - 1)
        var stable = committed
        while (stable < n && history.all { it[stable] == words[stable] }) stable++
        val fresh = if (stable > committed) words.subList(committed, stable).toList() else emptyList()
        committed = maxOf(committed, stable)
        return fresh
    }

    /** The segment's final hypothesis: commits everything not yet committed. */
    fun finalize(hypothesis: String): List<String> {
        val words = VoiceText.words(hypothesis)
        val fresh = if (committed < words.size) words.subList(committed, words.size).toList() else emptyList()
        reset()
        return fresh
    }
}
