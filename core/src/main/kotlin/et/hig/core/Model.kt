package et.hig.core

/** One law in the library, as listed in `laws/catalog.tsv`. */
data class LawInfo(
    val id: String,
    val shortTitle: String,
    val title: String,
    val proclamation: String,
    val year: String,
)

enum class HeadingKind { BOOK, TITLE, CHAPTER, SECTION, SUBSECTION }

/** A Book, Title, Chapter or Section heading, exactly as printed. */
data class Heading(
    val kind: HeadingKind,
    val label: String,
    val name: String,
    val page: String,
)

class Article(
    /** Position in the sequence; this is the number used to look the Article up. */
    val number: Int,
    /** The heading's number part as printed, e.g. "Article 17. " for Article 177. */
    val label: String,
    val title: String,
    /** Law text. Never edited after loading. */
    val paragraphs: List<String>,
    /** Editorial observations about the source file. Not part of the law. */
    val notes: List<String>,
    val firstPage: String,
    val lastPage: String,
    /** Enclosing headings, outermost first. */
    val path: List<Heading>,
) {
    /** The heading line as printed. */
    val heading: String get() = label + title

    /** The number the source prints, which differs from [number] where the source is wrong. */
    val printedNumber: Int
        get() {
            // A source may print a letter I for 1, or a space inside the number.
            val rest = label.replaceFirst(Regex("^Art(icle)?\\.?"), "")
            val printed = Regex("[0-9I][0-9I ]*").find(rest)?.value?.replace(" ", "")?.replace('I', '1')
            return printed?.toIntOrNull() ?: number
        }

    val pageRange: String get() = if (firstPage == lastPage) firstPage else "$firstPage–$lastPage"
}

/** A node in the table of contents: a heading with sub-headings and/or Articles. */
class TocNode(val heading: Heading) {
    val children = mutableListOf<TocNode>()
    val articles = mutableListOf<Int>()

    /** First and last Article number anywhere under this heading. */
    val articleRange: IntRange?
        get() {
            val all = allArticles()
            return if (all.isEmpty()) null else all.first()..all.last()
        }

    fun allArticles(): List<Int> = articles + children.flatMap { it.allArticles() }
}

data class PreambleBlock(val isHeading: Boolean, val text: String)

class Law(
    val preamble: List<PreambleBlock>,
    val books: List<TocNode>,
    val articles: List<Article>,
) {
    fun article(number: Int): Article? = articles.getOrNull(number - 1)
}
