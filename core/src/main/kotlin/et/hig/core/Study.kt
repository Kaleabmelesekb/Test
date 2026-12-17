package et.hig.core

import kotlin.random.Random

data class Question(
    val prompt: String,
    val options: List<String>,
    val correct: Int,
    /** The Article the question is about, so the reader can be opened on it. */
    val article: Int,
)

/** Quiz questions built only from the law's own headings. */
object Quiz {

    fun generate(law: Law, book: Int?, count: Int, random: Random): List<Question> {
        // Many headings repeat ("Definition"); only unique ones have one right answer.
        val occurrences = law.articles.groupingBy { key(it) }.eachCount()
        val scope = book?.let { law.books[it].allArticles().toSet() }
        val pool = law.articles.filter { occurrences[key(it)] == 1 && (scope == null || it.number in scope) }
        if (pool.size < OPTIONS) return emptyList()

        return pool.shuffled(random).take(count).mapIndexed { index, answer ->
            val others = pool.filter { it !== answer }.shuffled(random).take(OPTIONS - 1)
            val choices = (others + answer).shuffled(random)
            val askHeading = index % 2 == 0
            Question(
                prompt = if (askHeading) "What is the heading of Article ${answer.number}?"
                else "Which Article is headed “${answer.title.trim()}”?",
                options = choices.map { if (askHeading) it.title.trim() else "Article ${it.number}" },
                correct = choices.indexOf(answer),
                article = answer.number,
            )
        }
    }

    /** A stable pick that changes daily and visits every Article before repeating. */
    fun articleOfTheDay(epochDay: Long, articleCount: Int): Int =
        // 331 is prime and shares no factor with any realistic Article count.
        (Math.floorMod(epochDay * 331, articleCount.toLong()) + 1).toInt()

    private const val OPTIONS = 4

    private fun key(article: Article) = NormalizedText.of(article.title).value.trim()
}
