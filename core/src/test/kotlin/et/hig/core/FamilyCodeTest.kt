package et.hig.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The converter read the PDF with pdfplumber; this checks it against pdftotext. */
class FamilyCodeTest {
    private val law = TestFiles.family

    private fun letters(text: String) = text.filterNot { it.isWhitespace() }

    private fun shipped(): String = TestFiles.familyData.split("\n").joinToString(" ") { row ->
        val f = row.split("\t")
        when (f[0]) {
            "H", "P" -> f[1]
            "S" -> f[2] + " " + f[3]
            "A" -> f[2] + f[3]
            else -> "" // notes and section markers are not law text
        }
    }

    @Test
    fun everyCharacterOfThePdfIsShippedInOrderAndNothingIsAdded() {
        // The two tools disagree about some spaces, so words are checked separately.
        val expected = letters(TestFiles.familyText)
        val actual = letters(shipped())
        val first = (0 until minOf(expected.length, actual.length)).firstOrNull { expected[it] != actual[it] }
        if (first != null) {
            val from = (first - 40).coerceAtLeast(0)
            assertEquals(
                "first difference at character $first",
                expected.substring(from, (first + 40).coerceAtMost(expected.length)),
                actual.substring(from, (first + 40).coerceAtMost(actual.length)),
            )
        }
        assertEquals(expected.length, actual.length)
        assertTrue(actual.length > 70_000)
    }

    @Test
    fun wordsAreNotRunTogetherOrSplit() {
        fun words(text: String) = text.replace(Regex("(?<=[A-Za-z])-\\s+"), "-")
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
        // The one known difference: a superscript "th" that pdftotext separates from "Day".
        assertEquals(words(TestFiles.familyText.replace(Regex("4th\\s+Day"), "4thDay")), words(shipped()))
    }

    @Test
    fun thereAre323ArticlesAndThirteenChapters() {
        assertEquals((1..323).toList(), law.articles.map { it.number })
        assertEquals(13, law.books.size)
        assertEquals(listOf(113, 273), law.articles.filter { "Article ${it.number}" !in it.label && it.number > 1 && it.label.contains(Regex("\\d \\d|I ")) }.map { it.number })
    }

    @Test
    fun chapterPagesShowEveryArticleAndParagraph() {
        val lines = Reading.units(law).flatMap { Reading.lines(law, it) }
        assertEquals(law.articles.map { it.number }, lines.filterIsInstance<Line.ArticleHead>().map { it.article.number })
        assertEquals(law.articles.flatMap { it.paragraphs }, lines.filterIsInstance<Line.Body>().map { it.text })
    }

    @Test
    fun articlesOfTheCivilCodeAreNotLinked() {
        val links = law.article(319)!!.paragraphs.flatMap { CrossReferences.find(it, 323) }
        assertEquals(emptyList<Reference>(), links)
    }
}
