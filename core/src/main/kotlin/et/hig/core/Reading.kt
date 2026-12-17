package et.hig.core

/** One scrolling page: a Title of one Book, with everything under it. */
class ReadingUnit(val book: TocNode, val node: TocNode) {
    val articles: List<Int>
        get() = if (node === book && book.heading.kind == HeadingKind.BOOK) node.articles else node.allArticles()
}

sealed interface Line {
    data class Head(val heading: Heading) : Line
    data class ArticleHead(val article: Article) : Line
    data class Body(val article: Article, val text: String, val level: Int) : Line
}

object Reading {

    /** The Titles of every Book. A law without Books has one page for each Chapter. */
    fun units(law: Law): List<ReadingUnit> = law.books.flatMap { top ->
        if (top.heading.kind != HeadingKind.BOOK) return@flatMap listOf(ReadingUnit(top, top))
        // A Book with Articles outside any Title gets a page of its own, so none is lost.
        val own = if (top.articles.isEmpty()) emptyList() else listOf(ReadingUnit(top, top))
        own + top.children.map { ReadingUnit(top, it) }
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

        when {
            unit.node !== unit.book -> {
                add(Line.Head(unit.book.heading))
                walk(unit.node)
            }
            unit.book.heading.kind == HeadingKind.BOOK -> {
                add(Line.Head(unit.book.heading))
                articles(unit.book)
            }
            else -> walk(unit.node)
        }
    }
}
