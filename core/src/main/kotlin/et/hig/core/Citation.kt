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

/** The reader's own bookmarks, highlights and notes as shareable text. */
object Export {
    /** Every Article of a folder, in full, each with its citation. */
    fun folder(folder: Folder, laws: Map<String, Pair<LawInfo, Law>>): String = buildString {
        appendLine(folder.name)
        folder.refs.forEach { ref ->
            val (info, law) = laws[ref.lawId] ?: return@forEach
            val article = law.article(ref.article) ?: return@forEach
            appendLine()
            appendLine(Citation.shareText(info, article))
        }
    }

    fun text(data: UserData, laws: Map<String, Pair<LawInfo, Law>>): String = buildString {
        fun cite(ref: ArticleRef): String? {
            val (info, law) = laws[ref.lawId] ?: return null
            return law.article(ref.article)?.let { Citation.of(info, it) }
        }
        appendLine("My notes from Hig")
        appendLine(Citation.DISCLAIMER)

        if (data.bookmarks.isNotEmpty()) appendLine("\nBOOKMARKS")
        data.bookmarks.forEach { b -> cite(b.ref)?.let { appendLine("• $it") } }

        if (data.highlights.isNotEmpty()) appendLine("\nHIGHLIGHTS")
        data.highlights.forEach { h ->
            val citation = cite(h.ref) ?: return@forEach
            val paragraph = laws.getValue(h.ref.lawId).second.article(h.ref.article)
                ?.paragraphs?.find { it.hashCode() == h.paragraphHash } ?: return@forEach
            appendLine("• $citation\n  $paragraph")
        }

        data.folders.forEach { folder ->
            appendLine("\nFOLDER: ${folder.name}")
            folder.refs.forEach { ref -> cite(ref)?.let { appendLine("• $it") } }
        }

        if (data.notes.isNotEmpty()) appendLine("\nNOTES")
        data.notes.forEach { n -> cite(n.ref)?.let { appendLine("• $it\n  ${n.text}") } }
    }
}
