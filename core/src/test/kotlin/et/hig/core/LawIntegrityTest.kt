package et.hig.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The legal text must reach the reader exactly as supplied. This test works from
 * the source file on its own (it shares no code with the converter or the app's
 * parser) and compares every word, in order, with the data the app ships.
 */
class LawIntegrityTest {

    private fun sourceWords(): List<String> {
        val footer = "www.abyssinialaw.com"
        val lines = TestFiles.source.split("\n").map { it.removeSuffix("\r") }
        val end = lines.indexOfFirst { it.trim() == "Table of Contents" }
        assertTrue("contents list not found", end > 0)

        val kept = mutableListOf<String>()
        var i = 0
        while (i < end) {
            val line = lines[i]
            if (footer in line) {
                line.replace(footer, "").trim().takeIf { it.isNotEmpty() }?.let { kept += it }
                val pageLabel = lines.getOrNull(i + 2)?.trim().orEmpty()
                i += if (Regex("[ivx]+|\\d+").matches(pageLabel)) 3 else 1
            } else {
                if (line.isNotBlank()) kept += line.trim()
                i++
            }
        }

        val text = StringBuilder()
        var hyphenated = false
        for (line in kept) {
            if (text.isNotEmpty() && !hyphenated) text.append(' ')
            hyphenated = line.endsWith('\u0002')
            text.append(line.replace('\u0002', '-'))
        }
        return words(text.toString())
    }

    private fun shippedWords(): List<String> =
        TestFiles.data.split("\n").flatMap { row ->
            val f = row.split("\t")
            when (f[0]) {
                "H", "P" -> words(f[1])
                "S" -> words(f[2] + " " + f[3])
                "A" -> words(f[2] + f[3])
                else -> emptyList() // notes and section markers are not law text
            }
        }

    private fun words(text: String) = text.split(Regex("\\s+")).filter { it.isNotEmpty() }

    @Test
    fun everyWordOfTheSourceIsShippedInOrderAndNothingIsAdded() {
        val expected = sourceWords()
        val actual = shippedWords()
        val first = (0 until minOf(expected.size, actual.size)).firstOrNull { expected[it] != actual[it] }
        if (first != null) {
            val from = (first - 8).coerceAtLeast(0)
            assertEquals(
                "first difference at word $first",
                expected.subList(from, (first + 8).coerceAtMost(expected.size)).joinToString(" "),
                actual.subList(from, (first + 8).coerceAtMost(actual.size)).joinToString(" "),
            )
        }
        assertEquals(expected.size, actual.size)
        assertTrue("suspiciously little text", actual.size > 60_000)
    }

    @Test
    fun theSourceFileShippedInTheAppIsUntouched() {
        assertEquals(TestFiles.source, TestFiles.shippedSource)
    }

    @Test
    fun thereAre825ArticlesInOrder() {
        assertEquals((1..825).toList(), TestFiles.law.articles.map { it.number })
        assertTrue(TestFiles.law.articles.all { it.paragraphs.isNotEmpty() && it.title.isNotBlank() })
    }

    @Test
    fun onlyTheKnownMisprintHasADifferentPrintedNumber() {
        val differing = TestFiles.law.articles.filter { it.number != it.printedNumber }
        assertEquals(listOf(177 to 17), differing.map { it.number to it.printedNumber })
        assertTrue(differing.single().notes.isNotEmpty())
    }

    @Test
    fun missingNumbersInTheSourceAreFlaggedAndNotFilledIn() {
        val article = TestFiles.law.article(703)!!
        assertTrue(article.paragraphs.joinToString(" ").contains("provisions of TITLE , excluding"))
        assertTrue(article.notes.any { "missing" in it })
    }

    @Test
    fun penaltyClausesStandApartFromTheListTheyApplyTo() {
        for (number in listOf(807, 811, 813)) {
            val last = TestFiles.law.article(number)!!.paragraphs.last()
            assertTrue("Article $number: $last", last.startsWith("shall, upon conviction"))
        }
    }

    @Test
    fun theThreeBooksCoverEveryArticleOnce() {
        val books = TestFiles.law.books
        assertEquals(listOf("BOOK ONE", "BOOK TWO", "BOOK THREE"), books.map { it.heading.label })
        assertEquals((1..825).toList(), books.flatMap { it.allArticles() }.sorted())
        assertEquals(listOf(1..171, 172..587, 588..825), books.map { it.articleRange })
    }
}
