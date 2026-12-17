package et.hig.core

/**
 * Reads `law.tsv`: one record per line, tab separated. The format is described in
 * `tools/convert_commercial_code.py`, which writes it.
 */
object LawParser {

    fun parse(data: String): Law {
        val preamble = mutableListOf<PreambleBlock>()
        val books = mutableListOf<TocNode>()
        val articles = mutableListOf<Article>()
        val stack = mutableListOf<TocNode>()
        var pending: Pending? = null

        fun finishArticle() {
            pending?.let { articles += it.build() }
            pending = null
        }

        data.lineSequence().filter { it.isNotEmpty() }.forEachIndexed { index, line ->
            val f = line.split('\t')
            fun bad(): Nothing = error("Bad law data at record ${index + 1}: $line")
            when (f[0]) {
                "D" -> Unit
                "H" -> preamble += PreambleBlock(isHeading = true, text = f[1])
                "P" -> pending?.paragraphs?.add(f[1]) ?: preamble.add(PreambleBlock(false, f[1]))
                "N" -> (pending ?: bad()).notes.add(f[1])
                "S" -> {
                    finishArticle()
                    val heading = Heading(HeadingKind.valueOf(f[1]), f[2], f[3], f[4])
                    while (stack.isNotEmpty() && stack.last().heading.kind >= heading.kind) {
                        stack.removeAt(stack.lastIndex)
                    }
                    val node = TocNode(heading)
                    if (stack.isEmpty()) books += node else stack.last().children += node
                    stack += node
                }
                "A" -> {
                    finishArticle()
                    val number = f[1].toInt()
                    if (number != articles.size + 1) bad()
                    (stack.lastOrNull() ?: bad()).articles += number
                    pending = Pending(number, f[2], f[3], f[4], f[5], stack.map { it.heading })
                }
                else -> bad()
            }
        }
        finishArticle()
        return Law(preamble, books, articles)
    }

    private class Pending(
        val number: Int,
        val label: String,
        val title: String,
        val firstPage: String,
        val lastPage: String,
        val path: List<Heading>,
    ) {
        val paragraphs = mutableListOf<String>()
        val notes = mutableListOf<String>()
        fun build() = Article(number, label, title, paragraphs, notes, firstPage, lastPage, path)
    }
}

object Catalog {
    /** `laws/catalog.tsv`: id, short title, full title, proclamation, year. */
    fun parse(data: String): List<LawInfo> =
        data.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val f = line.split('\t')
                require(f.size == 5) { "Bad catalog line: $line" }
                LawInfo(f[0], f[1], f[2], f[3], f[4])
            }
            .toList()
}
