package et.hig.core

/** One scrolling page: a Title of one Book, with everything under it. */
class ReadingUnit(val book: TocNode, val node: TocNode) {
    val articles: List<Int> get() = node.allArticles()
}

sealed interface Line {
    data class Head(val heading: Heading) : Line
    data class ArticleHead(val article: Article) : Line
    data class Body(val article: Article, val text: String, val level: Int) : Line
}

object Reading {

    /** The Titles of every Book, in the order of the law. */
    fun units(law: Law): List<ReadingUnit> = law.books.flatMap { book ->
        // A Book with Articles outside any Title gets a page of its own, so none is lost.
        val own = if (book.articles.isEmpty()) emptyList() else listOf(ReadingUnit(book, book))
        own + book.children.map { ReadingUnit(book, it) }
    }

    /** Headings, Article headings and paragraphs of [unit], in printed order. */
    fun lines(law: Law, unit: ReadingUnit): List<Line> = buildList {
        fun articles(node: TocNode) = node.articles.forEach { number ->
            val article = checkNotNull(law.article(number))
            add(Line.ArticleHead(article))
            val levels = Layout.indentLevels(article.paragraphs)
            article.paragraphs.forEachIndexed { i, text -> add(Line.Body(article, text, levels[i])) }
        }

        fun walk(node: TocNode) {
            add(Line.Head(node.heading))
            articles(node)
            node.children.forEach(::walk)
        }

        add(Line.Head(unit.book.heading))
        if (unit.node === unit.book) articles(unit.book) else walk(unit.node)
    }
}
