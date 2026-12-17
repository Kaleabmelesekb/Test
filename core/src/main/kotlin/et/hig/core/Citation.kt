package et.hig.core

object Citation {
    const val DISCLAIMER = "Unofficial copy. Check the Federal Negarit Gazette before relying on it."

    fun of(law: LawInfo, article: Article): String {
        val misprint =
            if (article.printedNumber != article.number) " (printed as Article ${article.printedNumber} in the source file)"
            else ""
        return "Article ${article.number}$misprint, ${law.title}, ${law.proclamation}"
    }

    fun shareText(law: LawInfo, article: Article): String = buildString {
        appendLine(of(law, article))
        appendLine()
        appendLine(article.heading)
        article.paragraphs.forEach { appendLine(it) }
        article.notes.forEach { appendLine(); appendLine("Note (not part of the law): $it") }
        appendLine()
        append(DISCLAIMER)
    }

    fun paragraphText(law: LawInfo, article: Article, paragraph: String): String =
        "$paragraph\n\n— ${of(law, article)}\n$DISCLAIMER"
}
