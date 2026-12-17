package et.hig.core

data class ArticleRef(val lawId: String, val article: Int)

data class Bookmark(val ref: ArticleRef, val savedAt: Long)

/**
 * A coloured paragraph. It is tied to the paragraph's text, not its position, so
 * it can never silently move onto different words if a law file is revised.
 */
data class Highlight(val ref: ArticleRef, val paragraphHash: Int, val color: Int, val savedAt: Long)

data class Note(val ref: ArticleRef, val text: String, val savedAt: Long)

data class Visit(val ref: ArticleRef, val at: Long)

/** Everything the reader saves. Immutable; each change returns a new value. */
data class UserData(
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val notes: List<Note> = emptyList(),
    /** Newest first, one entry per Article. */
    val history: List<Visit> = emptyList(),
    val read: Set<ArticleRef> = emptySet(),
) {
    fun isBookmarked(ref: ArticleRef) = bookmarks.any { it.ref == ref }

    fun toggleBookmark(ref: ArticleRef, now: Long): UserData =
        if (isBookmarked(ref)) copy(bookmarks = bookmarks.filterNot { it.ref == ref })
        else copy(bookmarks = listOf(Bookmark(ref, now)) + bookmarks)

    fun highlightColor(ref: ArticleRef, paragraph: String): Int? =
        highlights.find { it.ref == ref && it.paragraphHash == paragraph.hashCode() }?.color

    /** A null [color] removes the highlight. */
    fun highlight(ref: ArticleRef, paragraph: String, color: Int?, now: Long): UserData {
        val others = highlights.filterNot { it.ref == ref && it.paragraphHash == paragraph.hashCode() }
        return copy(
            highlights = if (color == null) others
            else listOf(Highlight(ref, paragraph.hashCode(), color, now)) + others
        )
    }

    fun note(ref: ArticleRef) = notes.find { it.ref == ref }

    /** Blank text removes the note. */
    fun setNote(ref: ArticleRef, text: String, now: Long): UserData {
        val others = notes.filterNot { it.ref == ref }
        return copy(notes = if (text.isBlank()) others else listOf(Note(ref, text, now)) + others)
    }

    fun visit(ref: ArticleRef, now: Long): UserData = copy(
        history = (listOf(Visit(ref, now)) + history.filterNot { it.ref == ref }).take(HISTORY_LIMIT),
        read = read + ref,
    )

    fun clearHistory(): UserData = copy(history = emptyList())

    fun resetProgress(): UserData = copy(read = emptySet())

    companion object {
        const val HISTORY_LIMIT = 100
    }
}

/** A line-per-record text format for [UserData]. */
object UserDataCodec {

    fun encode(data: UserData): String = buildString {
        fun row(vararg fields: Any) = appendLine(fields.joinToString("\t"))
        data.bookmarks.forEach { row("B", it.ref.lawId, it.ref.article, it.savedAt) }
        data.highlights.forEach { row("H", it.ref.lawId, it.ref.article, it.paragraphHash, it.color, it.savedAt) }
        data.notes.forEach { row("N", it.ref.lawId, it.ref.article, it.savedAt, escape(it.text)) }
        data.history.forEach { row("V", it.ref.lawId, it.ref.article, it.at) }
        data.read.forEach { row("R", it.lawId, it.article) }
    }

    /** A damaged line is skipped, so it cannot cost the reader everything else. */
    fun decode(text: String): UserData {
        val bookmarks = mutableListOf<Bookmark>()
        val highlights = mutableListOf<Highlight>()
        val notes = mutableListOf<Note>()
        val history = mutableListOf<Visit>()
        val read = mutableSetOf<ArticleRef>()
        for (line in text.lineSequence()) {
            val f = line.split('\t')
            runCatching {
                val ref = ArticleRef(f[1], f[2].toInt())
                when (f[0]) {
                    "B" -> bookmarks += Bookmark(ref, f[3].toLong())
                    "H" -> highlights += Highlight(ref, f[3].toInt(), f[4].toInt(), f[5].toLong())
                    "N" -> notes += Note(ref, unescape(f[4]), f[3].toLong())
                    "V" -> history += Visit(ref, f[3].toLong())
                    "R" -> read += ref
                }
            }
        }
        return UserData(bookmarks, highlights, notes, history, read)
    }

    private fun escape(s: String) =
        s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

    private fun unescape(s: String): String = buildString {
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) {
                append(
                    when (s[++i]) {
                        't' -> '\t'
                        'n' -> '\n'
                        'r' -> '\r'
                        else -> s[i]
                    }
                )
            } else {
                append(s[i])
            }
            i++
        }
    }
}
