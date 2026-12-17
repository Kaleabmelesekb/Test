package et.hig.core

data class SearchHit(
    val lawId: String,
    val article: Int,
    /** An excerpt of the original text, with "…" where it was cut. */
    val snippet: String,
    val snippetMatches: List<IntRange>,
    val headingMatches: List<IntRange>,
    val score: Int,
)

/** Full-text search over one law. Build once; queries are cheap afterwards. */
class SearchIndex(private val lawId: String, private val law: Law) {

    private class Entry(val article: Article) {
        val body = article.paragraphs.joinToString(" ")
        val heading = NormalizedText.of(article.heading)
        val title = NormalizedText.of(article.title)
        val text = NormalizedText.of(body)
        val within = NormalizedText.of(article.path.joinToString(" / ") { it.name })
    }

    private val entries by lazy { law.articles.map(::Entry) }

    /**
     * Every word must appear (in the heading or the text). Put words in quotes to
     * match them as a phrase. "12", "art 12" or "Article 12" lists that Article
     * first, followed by the places that mention it.
     *
     * @param book index into [Law.books], or null for the whole law.
     */
    fun search(query: String, book: Int? = null): List<SearchHit> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val allowed = book?.let { law.books[it].allArticles().toSet() }

        articleNumber.matchEntire(trimmed)?.let { m ->
            return numberSearch(m.groupValues[1].toInt(), allowed)
        }

        val terms = terms(trimmed)
        if (terms.isEmpty()) return emptyList()
        val phrase = terms.joinToString(" ")

        return entries
            .filter { allowed == null || it.article.number in allowed }
            .mapNotNull { e ->
                if (terms.any { it !in e.title.value && it !in e.text.value }) return@mapNotNull null
                var score = 0
                if (phrase == e.title.value) score += 2000
                if (phrase in e.title.value) score += 1000
                if (terms.all { it in e.title.value }) score += 500
                // e.g. the Articles of the Title "LIMITED LIABILITY PARTNERSHIP".
                if (phrase in e.within.value) score += 400
                if (phrase in e.text.value) score += 200
                score += terms.sumOf { occurrences(e.text.value, it).size }.coerceAtMost(50)
                hit(e, terms, phrase, score)
            }
            .sortedWith(compareByDescending<SearchHit> { it.score }.thenBy { it.article })
    }

    private fun numberSearch(number: Int, allowed: Set<Int>?): List<SearchHit> {
        val mention = Regex("(?<![-\\w])Articles? \\(?$number(?!\\d)", RegexOption.IGNORE_CASE)
        return entries
            .filter { allowed == null || it.article.number in allowed }
            .mapNotNull { e ->
                val found = mention.find(e.body)
                when {
                    e.article.number == number -> {
                        val (snippet, _) = excerpt(e.body, emptyList())
                        SearchHit(lawId, number, snippet, emptyList(), emptyList(), Int.MAX_VALUE)
                    }
                    found != null -> {
                        val (snippet, marks) = excerpt(e.body, listOf(found.range))
                        SearchHit(lawId, e.article.number, snippet, marks, emptyList(), 0)
                    }
                    else -> null
                }
            }
            .sortedWith(compareByDescending<SearchHit> { it.score }.thenBy { it.article })
    }

    private fun hit(e: Entry, terms: List<String>, phrase: String, score: Int): SearchHit {
        val inBody = occurrences(e.text.value, phrase).ifEmpty {
            terms.flatMap { occurrences(e.text.value, it) }
        }.map { e.text.originalRange(it.first, it.last + 1) }.sortedBy { it.first }
        val inHeading = terms.flatMap { occurrences(e.heading.value, it) }
            .map { e.heading.originalRange(it.first, it.last + 1) }
        val (snippet, marks) = excerpt(e.body, inBody)
        return SearchHit(lawId, e.article.number, snippet, marks, inHeading, score)
    }

    private companion object {
        val articleNumber = Regex("(?:art(?:icle)?\\.?\\s*)?(\\d{1,4})", RegexOption.IGNORE_CASE)
        val token = Regex("\"([^\"]+)\"|(\\S+)")

        fun terms(query: String): List<String> {
            val straight = query.replace('“', '"').replace('”', '"')
            return token.findAll(straight)
                .map { it.groups[1]?.value ?: it.groups[2]!!.value.trim('"') }
                .map { NormalizedText.of(it).value.trim() }
                .filter { it.isNotEmpty() }
                .toList()
        }

        fun occurrences(haystack: String, needle: String): List<IntRange> {
            val found = mutableListOf<IntRange>()
            var from = haystack.indexOf(needle)
            while (from >= 0) {
                found += from until from + needle.length
                from = haystack.indexOf(needle, from + needle.length)
            }
            return found
        }

        /** A window of [body] around the first match, cut at word boundaries. */
        fun excerpt(body: String, matches: List<IntRange>): Pair<String, List<IntRange>> {
            val anchor = matches.firstOrNull()?.first ?: 0
            var start = (anchor - 60).coerceAtLeast(0)
            if (start > 0) start = body.indexOf(' ', start).let { if (it in 0 until anchor) it + 1 else anchor }
            var end = (start + 180).coerceAtMost(body.length)
            if (end < body.length) end = body.lastIndexOf(' ', end).let { if (it > anchor) it else end }
            val prefix = if (start > 0) "…" else ""
            val suffix = if (end < body.length) "…" else ""
            val marks = matches
                .filter { it.first >= start && it.last < end }
                .map { (it.first - start + prefix.length)..(it.last - start + prefix.length) }
            return prefix + body.substring(start, end) + suffix to marks
        }
    }
}
