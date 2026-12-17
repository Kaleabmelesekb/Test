package et.hig.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyTest {
    private val a = ArticleRef("x", 1)
    private val b = ArticleRef("x", 2)

    @Test
    fun foldersTabsAndStudiedMarksSurviveSaving() {
        val data = UserData()
            .createFolder(" Case\tone ").createFolder("Empty").createFolder("Empty")
            .toggleInFolder("Case\tone", b).toggleInFolder("Case\tone", a)
            .openTab(b).openTab(a).openTab(b)
            .toggleStudied(b).toggleStudied(a)
        assertEquals(listOf("Case\tone", "Empty"), data.folders.map { it.name })
        assertEquals(listOf(b, a), data.tabs)
        assertEquals(data, UserDataCodec.decode(UserDataCodec.encode(data)))
        assertEquals(listOf(a), data.toggleInFolder("Case\tone", b).folders.first().refs)
    }

    @Test
    fun tabsAreLimited() {
        var data = UserData()
        (1..20).forEach { data = data.openTab(ArticleRef("x", it)) }
        assertEquals(UserData.TAB_LIMIT, data.tabs.size)
        assertEquals(20, data.tabs.last().article)
    }

    @Test
    fun studyNextFollowsTheLastMarkAndWraps() {
        assertEquals(1, UserData().nextToStudy("x", 3))
        assertEquals(3, UserData().toggleStudied(b).nextToStudy("x", 3))
        assertEquals(1, UserData().toggleStudied(ArticleRef("x", 3)).nextToStudy("x", 3))
        assertNull(UserData().toggleStudied(a).toggleStudied(b).nextToStudy("x", 2))
    }

    @Test
    fun mentionedByIsTheReverseOfMentions() {
        val law = TestFiles.law
        val reverse = CrossReferences.mentionedBy(law)
        assertTrue(reverse.isNotEmpty())
        law.articles.forEach { article ->
            CrossReferences.mentions(article, law.articles.size).forEach {
                assertTrue(article.number in reverse.getValue(it))
            }
        }
        assertEquals(
            law.articles.sumOf { CrossReferences.mentions(it, law.articles.size).size },
            reverse.values.sumOf { it.size },
        )
    }
}
