package et.hig.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val index = SearchIndex(TestFiles.info.id, TestFiles.law)

    @Test
    fun anArticleNumberGoesToThatArticle() {
        for (query in listOf("304", "art 304", "Art. 304", "article 304")) {
            assertEquals(query, 304, index.search(query).first().article)
        }
    }

    @Test
    fun headingMatchesComeFirst() {
        val top = index.search("goodwill").first()
        assertTrue(TestFiles.law.article(top.article)!!.title.contains("Goodwill"))
        assertTrue(top.headingMatches.isNotEmpty())
    }

    @Test
    fun articlesUnderAMatchingTitleRankHigh() {
        assertTrue(index.search("limited liability partnership").first().article in 221..233)
    }

    @Test
    fun hyphensAccentsAndCaseDoNotMatter() {
        assertEquals(index.search("pre-insolvency"), index.search("PREINSOLVENCY"))
        assertTrue(index.search("definition of cessation").any { it.article == 590 })
    }

    @Test
    fun quotedWordsMustAppearTogether() {
        val loose = index.search("trade register").size
        val phrase = index.search("\"commercial register\"")
        assertTrue(phrase.isNotEmpty())
        assertTrue(loose > 0)
        for (hit in phrase) {
            val article = TestFiles.law.article(hit.article)!!
            val text = (article.heading + " " + article.paragraphs.joinToString(" ")).lowercase()
            assertTrue("Article ${hit.article}", "commercial register" in text.replace("-", ""))
        }
    }

    @Test
    fun highlightsPointAtTheMatchedWords() {
        for (hit in index.search("goodwill").take(5)) {
            for (range in hit.snippetMatches) {
                assertEquals("goodwill", hit.snippet.substring(range).lowercase())
            }
        }
    }

    @Test
    fun aBookFilterStaysInsideThatBook() {
        assertTrue(index.search("trustee", book = 2).all { it.article >= 588 })
        assertTrue(index.search("trustee", book = 0).all { it.article <= 171 })
    }

    @Test
    fun nothingForBlankOrUnknownQueries() {
        assertTrue(index.search("   ").isEmpty())
        assertTrue(index.search("zzzzqqq").isEmpty())
    }
}

class ReadingTest {
    private val law = TestFiles.law
    private val units = Reading.units(law)
    private val lines = units.flatMap { Reading.lines(law, it) }

    @Test
    fun titlePagesShowEveryArticleOnceInOrder() {
        assertEquals((1..825).toList(), units.flatMap { it.articles })
        assertEquals((1..825).toList(), lines.filterIsInstance<Line.ArticleHead>().map { it.article.number })
    }

    @Test
    fun titlePagesShowEveryParagraph() {
        assertEquals(law.articles.flatMap { it.paragraphs }, lines.filterIsInstance<Line.Body>().map { it.text })
    }

    @Test
    fun titlePagesShowEveryHeading() {
        fun all(node: TocNode): List<Heading> = listOf(node.heading) + node.children.flatMap(::all)
        val shown = lines.filterIsInstance<Line.Head>().map { it.heading }.distinct()
        assertEquals(law.books.flatMap(::all), shown)
    }
}
