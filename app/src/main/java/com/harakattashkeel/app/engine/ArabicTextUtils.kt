package com.harakattashkeel.app.engine

import com.harakattashkeel.app.model.SuggestionOption
import com.harakattashkeel.app.model.TashkeelMode
import com.harakattashkeel.app.model.WordToken
import java.text.Normalizer
import kotlin.math.exp

object ArabicTextUtils {

    const val AI_CONFIDENCE_THRESHOLD = 0.75
    const val ALT_PROB_THRESHOLD = 0.04

    const val FATHA = '\u064E'
    const val DAMMA = '\u064F'
    const val KASRA = '\u0650'
    const val SHADDA = '\u0651'
    const val SUKUN = '\u0652'
    const val TATWEEL = '\u0640'

    val LABEL_TO_COMBO = arrayOf(
        "",             // 0: pad / no mark
        "",             // 1: none
        "\u064E",       // 2: fatha
        "\u064F",       // 3: damma
        "\u0650",       // 4: kasra
        "\u0652",       // 5: sukun
        "\u0651",       // 6: shadda
        "\u0651\u064E", // 7: shadda + fatha
        "\u0651\u064F", // 8: shadda + damma
        "\u0651\u0650", // 9: shadda + kasra
        "\u064B",       // 10: fathatan
        "\u064C",       // 11: dammatan
        "\u064D",       // 12: kasratan
        "\u0651\u064B", // 13: shadda + fathatan
        "\u0651\u064C", // 14: shadda + dammatan
        "\u0651\u064D"  // 15: shadda + kasratan
    )

    private val HARAKAT_MARKS = setOf(
        '\u064B', '\u064C', '\u064D', '\u064E', '\u064F',
        '\u0650', '\u0651', '\u0652', '\u0653', '\u0654',
        '\u0655', '\u0656', '\u0657', '\u0658', '\u0670'
    )
    private val TANWIN_SET = setOf('\u064B', '\u064C', '\u064D')

    private val DIACRITIC_STRIP_RE = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val ICHKIL_DIACRITIC_RE = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private val ZERO_WIDTH_RE = Regex("[\\u200B-\\u200F\\uFEFF]")
    private val MULTI_SPACE_RE = Regex("\\s+")
    private val ANY_HARAKAT_RE = Regex("[\\u064B-\\u065F\\u0670]")
    private val TRAILING_HARAKAT_RE = Regex("[\\u064B-\\u065F\\u0670]$")
    private val EDGE_PUNCT_RE =
        Regex("^([^\\u0621-\\u064A\\u064B-\\u065F\\u0670]*)([\\s\\S]*?)([^\\u0621-\\u064A\\u064B-\\u065F\\u0670]*)$")
    private val STRAY_EMBEDDED_RE = Regex("[0-9a-zA-Z_*#@^~|<>\\\\/]")
    private val REPEATED_AR_RE = Regex("([\\u0621-\\u064A])\\1{2,}")
    private val REPEATED_VOWEL_RE = Regex("([\\u064B-\\u0650\\u0652])\\1")

    private val ICHKIL_CHAR_MAP = mapOf(
        '\u0671' to '\u0627',
        '\u06CC' to '\u064A',
        '\u06A9' to '\u0643',
        '\u06C1' to '\u0647',
        '\u00A0' to ' '
    )

    data class EdgeParts(val lead: String, val core: String, val tail: String)

    data class CharAlt(val combo: String, val prob: Double)

    data class CharEntry(
        val ch: Char,
        val isAr: Boolean,
        val bestCombo: String,
        val p1: Double,
        val alts: List<CharAlt>
    )

    fun isIchkilArabicLetter(ch: Char): Boolean {
        return ch in '\u0621'..'\u063A' || ch in '\u0641'..'\u064A'
    }

    fun isArabicLetter(ch: Char): Boolean {
        return ch in '\u0621'..'\u064A'
    }

    fun countArabicLetters(text: String): Int {
        var count = 0
        for (ch in text) {
            if (isArabicLetter(ch)) count++
        }
        return count
    }

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(MULTI_SPACE_RE).count { it.isNotEmpty() }
    }

    fun hasAnyHarakat(text: String): Boolean = ANY_HARAKAT_RE.containsMatchIn(text)

    fun stripAllHarakat(text: String): String = DIACRITIC_STRIP_RE.replace(text, "")

    /**
     * Exact Ichkil pre-inference normalization:
     * NFC -> CHAR_MAP -> drop zero-width chars -> collapse whitespace & trim -> strip diacritics + tatweel
     */
    fun normalizeForIchkil(text: String): String {
        val nfc = Normalizer.normalize(text, Normalizer.Form.NFC)
        val mapped = buildString(nfc.length) {
            for (ch in nfc) {
                append(ICHKIL_CHAR_MAP[ch] ?: ch)
            }
        }
        val noZw = ZERO_WIDTH_RE.replace(mapped, "")
        val collapsed = MULTI_SPACE_RE.replace(noZw, " ").trim()
        return ICHKIL_DIACRITIC_RE.replace(collapsed, "").replace(TATWEEL.toString(), "")
    }

    /**
     * User-facing Normalize mode (matches server.mjs normalizeArabicText).
     */
    fun normalizeArabicText(text: String): String {
        val nfc = Normalizer.normalize(text, Normalizer.Form.NFC)
        val out = buildString(nfc.length) {
            for (ch in nfc) {
                when (ch) {
                    '\u0622', '\u0623', '\u0625', '\u0671' -> append('\u0627')
                    '\u06CC' -> append('\u064A')
                    '\u06A9' -> append('\u0643')
                    '\u06C1' -> append('\u0647')
                    '\u0640' -> Unit
                    else -> append(ch)
                }
            }
        }
        return ZERO_WIDTH_RE.replace(out, "")
    }

    fun stripEdgePunctuation(token: String): EdgeParts {
        val m = EDGE_PUNCT_RE.find(token) ?: return EdgeParts(token, "", "")
        val core = m.groupValues[2]
        if (core.isEmpty()) return EdgeParts(token, "", "")
        return EdgeParts(m.groupValues[1], core, m.groupValues[3])
    }

    fun stripLastMarkFromWord(word: String): String {
        val parts = stripEdgePunctuation(word)
        if (parts.core.isEmpty()) return word
        var out = parts.core
        while (TRAILING_HARAKAT_RE.containsMatchIn(out)) {
            out = out.dropLast(1)
        }
        return parts.lead + out + parts.tail
    }

    fun reduceWordHarakat(word: String): String {
        val parts = stripEdgePunctuation(word)
        if (parts.core.isEmpty() || !hasAnyHarakat(parts.core)) return word

        data class Unit(val ch: Char, var marks: String = "")

        val units = mutableListOf<Unit>()
        for (ch in parts.core) {
            if (ch in HARAKAT_MARKS) {
                if (units.isNotEmpty()) units.last().marks += ch
            } else {
                units.add(Unit(ch))
            }
        }

        val lastIdx = units.lastIndex
        for (i in units.indices) {
            val cur = units[i]
            val prev = if (i > 0) units[i - 1] else null
            val next = if (i + 1 < units.size) units[i + 1] else null
            val hasShadda = cur.marks.contains(SHADDA)
            val hasTanwin = cur.marks.any { it in TANWIN_SET }
            if (hasShadda || hasTanwin) continue

            if (cur.marks == FATHA.toString() && next != null && (next.ch == 'ا' || next.ch == 'ى') && next.marks.isEmpty()) {
                cur.marks = ""
                continue
            }
            if (cur.marks == KASRA.toString() && next != null && next.ch == 'ي' && next.marks.isEmpty()) {
                cur.marks = ""
                continue
            }
            if (cur.marks == DAMMA.toString() && next != null && next.ch == 'و' && next.marks.isEmpty()) {
                cur.marks = ""
                continue
            }
            if (cur.marks == SUKUN.toString()) {
                val isAlLam = cur.ch == 'ل' &&
                    prev != null && prev.ch == 'ا' &&
                    (i == 1 || (i == 2 && "وفبك".contains(units[0].ch)))
                if (isAlLam || i < lastIdx) {
                    cur.marks = ""
                }
            }
        }

        return parts.lead + units.joinToString("") { it.ch + it.marks } + parts.tail
    }

    fun softmax(logits: FloatArray, offset: Int, length: Int): DoubleArray {
        var max = Double.NEGATIVE_INFINITY
        for (i in 0 until length) {
            val v = logits[offset + i].toDouble()
            if (v > max) max = v
        }
        val exps = DoubleArray(length)
        var sum = 0.0
        for (i in 0 until length) {
            val e = exp(logits[offset + i].toDouble() - max)
            exps[i] = e
            sum += e
        }
        if (sum > 0.0) {
            for (i in 0 until length) exps[i] /= sum
        }
        return exps
    }

    fun splitLongLine(text: String, maxLen: Int = 800): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val chunks = mutableListOf<String>()
        var remaining = text
        val separators = listOf(". ", "، ", "؛ ", ": ", "! ", "? ", "؟ ", " ")
        while (remaining.length > maxLen) {
            var cut = -1
            for (sep in separators) {
                val idx = remaining.lastIndexOf(sep, maxLen)
                if (idx > 80) {
                    cut = idx + sep.length
                    break
                }
            }
            if (cut == -1) cut = maxLen
            chunks.add(remaining.substring(0, cut))
            remaining = remaining.substring(cut)
        }
        if (remaining.isNotEmpty()) chunks.add(remaining)
        return chunks
    }

    fun buildWordSuggestions(
        charEntries: List<CharEntry>,
        bestWord: String,
        bestConfidence: Double,
        maxSuggestions: Int = 5
    ): List<SuggestionOption> {
        val candidates = mutableListOf<SuggestionOption>()
        val uncertain = charEntries
            .filter { it.isAr && it.alts.isNotEmpty() }
            .sortedBy { it.p1 }

        for (pos in uncertain.take(3)) {
            for (alt in pos.alts) {
                val rebuilt = buildString {
                    for (e in charEntries) {
                        append(e.ch)
                        append(if (e === pos) alt.combo else e.bestCombo)
                    }
                }
                candidates.add(SuggestionOption(rebuilt, alt.prob))
            }
        }

        // Pairwise combo for top 2 uncertain letters
        if (uncertain.size >= 2) {
            val u1 = uncertain[0]
            val u2 = uncertain[1]
            val alt1 = u1.alts.firstOrNull()
            val alt2 = u2.alts.firstOrNull()
            if (alt1 != null && alt2 != null) {
                val rebuilt = buildString {
                    for (e in charEntries) {
                        append(e.ch)
                        when {
                            e === u1 -> append(alt1.combo)
                            e === u2 -> append(alt2.combo)
                            else -> append(e.bestCombo)
                        }
                    }
                }
                candidates.add(SuggestionOption(rebuilt, minOf(alt1.prob, alt2.prob)))
            }
        }

        candidates.sortByDescending { it.probability ?: 0.0 }

        val out = mutableListOf(SuggestionOption(bestWord, bestConfidence))
        val seen = mutableSetOf(bestWord)
        for (c in candidates) {
            if (seen.add(c.word)) {
                out.add(c)
            }
            if (out.size >= maxSuggestions) break
        }
        return out
    }

    fun needsAiRepair(token: WordToken, mode: TashkeelMode): Boolean {
        return needsAiRepair(token.chosen, mode, token.confidence)
    }

    fun needsAiRepair(word: String, mode: TashkeelMode, confidence: Double?): Boolean {
        val parts = stripEdgePunctuation(word)
        if (parts.core.isEmpty()) return false
        if (countArabicLetters(parts.core) < 2) return false

        if (STRAY_EMBEDDED_RE.containsMatchIn(parts.core)) return true
        if (REPEATED_AR_RE.containsMatchIn(parts.core) || parts.core.contains("ةة")) return true
        if (REPEATED_VOWEL_RE.containsMatchIn(parts.core)) return true
        if (!hasAnyHarakat(parts.core)) return true

        if ((mode == TashkeelMode.FULL || mode == TashkeelMode.REDUCED) &&
            confidence != null &&
            confidence < AI_CONFIDENCE_THRESHOLD
        ) {
            return true
        }
        return false
    }

    fun applyFixedWord(originalToken: String, fixedText: String): String {
        val parts = stripEdgePunctuation(originalToken)
        val rawFixed = fixedText.trim()
        val cleanedFixed = stripEdgePunctuation(rawFixed).core.ifEmpty { rawFixed }
        if (cleanedFixed.isEmpty()) return originalToken
        return parts.lead + cleanedFixed + parts.tail
    }

    fun buildContextWindow(words: List<String>, idx: Int, radius: Int = 2): String {
        val start = maxOf(0, idx - radius)
        val end = minOf(words.size, idx + radius + 1)
        return words.subList(start, end)
            .joinToString(" ") { stripAllHarakat(it) }
            .take(90)
    }
}
