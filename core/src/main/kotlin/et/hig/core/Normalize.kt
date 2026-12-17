package et.hig.core

import java.text.Normalizer

/**
 * Text folded for matching, with a map back to the original positions. Used only
 * to search; what is displayed is always the original.
 */
class NormalizedText private constructor(val value: String, private val origin: IntArray) {

    /** The range in the original text that produced `value[start until end]`. */
    fun originalRange(start: Int, end: Int): IntRange = origin[start]..origin[end - 1]

    companion object {
        fun of(text: String): NormalizedText {
            val out = StringBuilder(text.length)
            val origin = IntArray(text.length)
            var n = 0
            for ((i, raw) in text.withIndex()) {
                val c = when (raw) {
                    // The source hyphenates inconsistently: "Sub-Article", "SubArticle".
                    '-', '–', '—', '\u00AD' -> continue
                    '’', '‘', '`', '´' -> '\''
                    '“', '”', '«', '»' -> '"'
                    else -> fold(raw)
                }
                if (c.isWhitespace()) {
                    if (out.isEmpty() || out.last() == ' ') continue
                    out.append(' ')
                } else {
                    out.append(c)
                }
                origin[n++] = i
            }
            return NormalizedText(out.toString(), origin)
        }

        private fun fold(c: Char): Char {
            val lower = c.lowercaseChar()
            if (lower.code < 128) return lower
            // Drop accents, so "definition" finds "Définition". Ethiopic is unchanged.
            val base = Normalizer.normalize(lower.toString(), Normalizer.Form.NFD)[0]
            return if (base.code < 128) base else lower
        }
    }
}
