package et.hig.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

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

class CrossReferenceTest {
    private fun targets(text: String) = CrossReferences.find(text, 825).map { it.article }

    @Test
    fun linksArticlesOfThisCode() {
        assertEquals(listOf(5), targets("they carry on activities under Article 5."))
        assertEquals(listOf(187, 211), targets("the provisions of Articles 187-211 of this Code shall apply"))
        assertEquals(listOf(296, 297, 298, 300, 312), targets("Article 296, Article 297, 298, 300-312 of this Code"))
        assertEquals(listOf(141), targets("an application under Sub-Article (1) of Article 141 the creditors"))
    }

    @Test
    fun aSubArticleNumberIsNotAnArticle() {
        assertEquals(listOf(720), targets("Article 720 Sub-Article (1) (e) of this Code."))
        assertEquals(listOf(5), targets("Article 5 (1) and (2) of this Code"))
        assertEquals(emptyList<Int>(), targets("under Sub-Article (2) of this Article"))
    }

    @Test
    fun leavesOtherLawsAlone() {
        assertEquals(emptyList<Int>(), targets("Article 34 of the Constitution"))
        assertEquals(emptyList<Int>(), targets("Article 5 of the Civil Code"))
        assertEquals(emptyList<Int>(), targets("Article 5 Sub-Article (2) of the Civil Code"))
        assertEquals(emptyList<Int>(), targets("Articles 5 and 6 of the Proclamation"))
        assertEquals(emptyList<Int>(), targets("the Civil Code, Article 100"))
        assertEquals(emptyList<Int>(), targets("Article 2005 of this Code"))
    }

    @Test
    fun linkedTextIsTheNumberItself() {
        val text = "Articles 448 and 457 apply."
        val found = CrossReferences.find(text, 825)
        assertEquals(listOf("Articles 448", "457"), found.map { text.substring(it.range) })
    }
}

class LayoutAndPagesTest {
    @Test
    fun indentsListsWithoutTouchingThem() {
        val lines = listOf("1/ one", "a) two", "i) three", "h) four", "i) five", "shall, upon conviction")
        assertEquals(listOf(0, 1, 2, 1, 1, 0), Layout.indentLevels(lines))
    }

    @Test
    fun sourcePagesAddUpToTheWholeFile() {
        val pages = SourcePages.split(TestFiles.source)
        assertEquals(TestFiles.source, pages.joinToString("") { it.text })
        assertEquals("cover", pages.first().label)
        for (article in TestFiles.law.articles) {
            val page = pages.first { it.label == article.firstPage }.text
            assertTrue("Article ${article.number} on page ${article.firstPage}", article.label.trim() in page)
        }
    }
}

class CitationAndStudyTest {
    private val law = TestFiles.law
    private val info = TestFiles.info

    @Test
    fun citationsNameTheProclamationAndAdmitTheMisprint() {
        assertEquals(
            "Article 1, Commercial Code of the Federal Democratic Republic of Ethiopia, Proclamation No. 1243/2021",
            Citation.of(info, law.article(1)!!),
        )
        assertTrue("printed as Article 17" in Citation.of(info, law.article(177)!!))
    }

    @Test
    fun sharedTextCarriesEveryParagraph() {
        val article = law.article(5)!!
        val shared = Citation.shareText(info, article)
        assertTrue(article.paragraphs.all { it in shared })
        assertTrue(Citation.DISCLAIMER in shared)
    }

    @Test
    fun exportKeepsHighlightedTextAndNotes() {
        val article = law.article(2)!!
        val ref = ArticleRef(info.id, 2)
        val data = UserData().toggleBookmark(ref, 1)
            .highlight(ref, article.paragraphs.first(), 0, 2)
            .setNote(ref, "ask about this", 3)
        val text = Export.text(data, mapOf(info.id to (info to law)))
        assertTrue(article.paragraphs.first() in text)
        assertTrue("ask about this" in text)
        assertTrue(Citation.of(info, article) in text)
    }

    @Test
    fun quizQuestionsHaveOneRightAnswer() {
        val questions = Quiz.generate(law, book = 1, count = 20, random = Random(7))
        assertEquals(20, questions.size)
        for (q in questions) {
            assertEquals(4, q.options.toSet().size)
            val article = law.article(q.article)!!
            val expected = if (q.prompt.startsWith("What")) article.title.trim() else "Article ${article.number}"
            assertEquals(expected, q.options[q.correct])
        }
    }

    @Test
    fun articleOfTheDayVisitsEveryArticle() {
        assertEquals(825, (0L until 825).map { Quiz.articleOfTheDay(it, 825) }.toSet().size)
        assertTrue(Quiz.articleOfTheDay(-3, 825) in 1..825)
    }
}

class UserDataTest {
    private val ref = ArticleRef("law", 12)

    @Test
    fun survivesSavingAndLoading() {
        val data = UserData()
            .toggleBookmark(ref, 1)
            .highlight(ref, "some paragraph", 2, 3)
            .setNote(ref, "line one\nline\ttwo \\ end", 4)
            .visit(ref, 5)
        assertEquals(data, UserDataCodec.decode(UserDataCodec.encode(data)))
    }

    @Test
    fun changesCanBeUndone() {
        val data = UserData().toggleBookmark(ref, 1).highlight(ref, "p", 1, 1).setNote(ref, "n", 1)
        val cleared = data.toggleBookmark(ref, 2).highlight(ref, "p", null, 2).setNote(ref, "  ", 2)
        assertEquals(UserData(), cleared)
    }

    @Test
    fun aHighlightNeverMovesToOtherWords() {
        val data = UserData().highlight(ref, "the old wording", 1, 1)
        assertNull(data.highlightColor(ref, "the new wording"))
    }

    @Test
    fun aDamagedLineDoesNotLoseTheRest() {
        val data = UserDataCodec.decode("B\tlaw\t12\t1\ngarbage\nB\tlaw\tx\t1\nR\tlaw\t3\n")
        assertEquals(1, data.bookmarks.size)
        assertEquals(setOf(ArticleRef("law", 3)), data.read)
    }

    @Test
    fun historyIsNewestFirstWithoutRepeats() {
        val data = UserData().visit(ref, 1).visit(ArticleRef("law", 2), 2).visit(ref, 3)
        assertEquals(listOf(12, 2), data.history.map { it.ref.article })
    }
}
