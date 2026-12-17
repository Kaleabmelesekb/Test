package et.hig.core

/** A tappable "Article N" inside a paragraph. */
data class Reference(val range: IntRange, val article: Int)

/**
 * Finds references to other Articles of the same law.
 *
 * A wrong link in a legal text is worse than no link, so anything that might point
 * at another law ("Article 34 of the Constitution", "Civil Code Article 5") is
 * left as plain text.
 */
object CrossReferences {

    private val start = Regex("(?<![A-Za-z-])(?<![Ss]ub )(?<![Ss]ub -)Articles?\\s*(?=\\(?\\d)")
    private const val NOT_A_QUANTITY = "(?!\\d|\\s*%|\\s+(?:days|months|years|per\\s?cent|Birr)\\b)"
    private val firstNumber = Regex("^\\(?(\\d{1,4})\\)?$NOT_A_QUANTITY")
    // Later numbers in a list are bare: "(2)" there is a sub-article, not an Article.
    private val nextNumber = Regex("^(\\d{1,4})$NOT_A_QUANTITY")
    private val clause = Regex("^\\s*(?:(?:and|or|to|,|-)\\s*)?\\([0-9a-z]{1,4}\\)")
    private val separator = Regex("^\\s*(?:,\\s*and\\b|,\\s*or\\b|,|and\\b|or\\b|to\\b|&|-|–)\\s*(?:Articles?\\s*)?")
    private val subArticle = Regex(
        "^\\s*,?\\s*[Ss]ub ?-? ?[Aa]rticles?\\s*(?:\\([0-9a-z]{1,4}\\)[\\s,]*(?:(?:and|or|to|-)\\s*)?)+"
    )
    private val ofSomething = Regex("^\\s*,?\\s*of\\s+")
    private val ofThisLaw = Regex("^\\s*,?\\s*of\\s+this\\s+(?:Code|code|law|Law|Book|Title|Chapter|Section|SECTION)\\b")
    private val otherCodeBefore = Regex(
        "(?:Civil|Criminal|Penal|Maritime|Family|Labour)\\s+Code\\s*,?\\s*$|Proclamation\\s+No\\.?\\s*[\\d/]+\\s*,?\\s*$"
    )

    // "the Civil /Code of 1960 ... (Book One, Articles 198-338)" points elsewhere.
    private val otherCodeEarlier = Regex("(?:Civil|Criminal|Penal|Maritime|Labour)\\s*/?\\s*[Cc]ode\\b[^.]*$")

    /** For each Article, the other Articles of the same law whose text refers to it. */
    fun mentionedBy(law: Law): Map<Int, List<Int>> = buildMap<Int, MutableList<Int>> {
        law.articles.forEach { article ->
            mentions(article, law.articles.size).forEach { getOrPut(it) { mutableListOf() }.add(article.number) }
        }
    }

    /** The other Articles that [article] refers to, in order. */
    fun mentions(article: Article, articleCount: Int): List<Int> = article.paragraphs
        .flatMap { find(it, articleCount) }
        .map { it.article }
        .filter { it != article.number }
        .distinct()
        .sorted()

    fun find(paragraph: String, articleCount: Int): List<Reference> {
        val references = mutableListOf<Reference>()
        var consumed = 0
        for (trigger in start.findAll(paragraph)) {
            // "Article 296, Article 297" is one list; do not read its tail twice.
            if (trigger.range.first < consumed) continue
            val before = paragraph.substring(0, trigger.range.first)
            if (otherCodeBefore.containsMatchIn(before) || otherCodeEarlier.containsMatchIn(before)) continue
            val group = mutableListOf<Reference>()
            var at = trigger.range.last + 1
            var isFirst = true
            while (true) {
                val rest = paragraph.substring(at)
                val m = (if (isFirst) firstNumber else nextNumber).find(rest) ?: break
                val value = m.groupValues[1].toInt()
                val from = if (isFirst) trigger.range.first else at + m.groups[1]!!.range.first
                val to = at + m.groups[1]!!.range.last
                if (value in 1..articleCount) group += Reference(from..to, value)
                at += m.range.last + 1
                isFirst = false
                while (true) {
                    val skip = clause.find(paragraph.substring(at))
                        ?: subArticle.find(paragraph.substring(at))
                        ?: break
                    at += skip.value.length
                }
                val joiner = separator.find(paragraph.substring(at)) ?: break
                if (nextNumber.find(paragraph.substring(at + joiner.value.length)) == null) break
                at += joiner.value.length
            }
            consumed = at
            val tail = paragraph.substring(at)
            val external = ofSomething.containsMatchIn(tail) && !ofThisLaw.containsMatchIn(tail)
            if (!external) references += group
        }
        return references
    }
}
