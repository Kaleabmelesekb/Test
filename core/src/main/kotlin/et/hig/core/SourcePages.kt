package et.hig.core

/** One page of the supplied file, untouched. */
data class SourcePage(val label: String, val text: String)

/**
 * Cuts the supplied file into its pages so a reader can check any Article against
 * it. Joining the pages' text gives back the file exactly.
 */
object SourcePages {
    private val pageEnd = Regex("www\\.abyssinialaw\\.com[ \\t]*\\r?\\n(?:\\r?\\n)?")
    private val pageNumber = Regex("[ivx]+|\\d+")

    fun split(source: String): List<SourcePage> {
        val chunks = mutableListOf<String>()
        var from = 0
        for (m in pageEnd.findAll(source)) {
            chunks += source.substring(from, m.range.last + 1)
            from = m.range.last + 1
        }
        if (from < source.length) chunks += source.substring(from)

        var unnumbered = 0
        return chunks.mapIndexed { index, chunk ->
            val first = chunk.lineSequence().first().trim()
            val label = when {
                index == 0 -> "cover"
                pageNumber.matches(first) -> first
                else -> "contents ${++unnumbered}"
            }
            SourcePage(label, chunk)
        }
    }
}
