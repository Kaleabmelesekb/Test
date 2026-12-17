package et.hig.core

data class ArticleRef(val lawId: String, val article: Int)

data class Bookmark(val ref: ArticleRef, val savedAt: Long)

/**
 * A coloured paragraph. It is tied to the paragraph's text, not its position, so
 * it can never silently move onto different words if a law file is revised.
 */
data class Highlight(
    val ref: ArticleRef,
    val paragraphHash: Int,
    val color: Int,
    val savedAt: Long,
    val start: Int = 0,
    /** Exclusive; -1 means to the end of the paragraph. */
    val end: Int = -1,
) {
    /** The marked characters of [paragraph]. */
    fun range(paragraph: String): IntRange {
        val last = if (end < 0) paragraph.length else end.coerceAtMost(paragraph.length)
        return start.coerceIn(0, last) until last
    }
}

data class Note(val ref: ArticleRef, val text: String, val savedAt: Long)

data class Visit(val ref: ArticleRef, val at: Long)

/** Articles the reader grouped together, for a case or a topic. */
data class Folder(val name: String, val refs: List<ArticleRef> = emptyList())

/** Everything the reader saves. Immutable; each change returns a new value. */
data class UserData(
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val notes: List<Note> = emptyList(),
    /** Newest first, one entry per Article. */
    val history: List<Visit> = emptyList(),
    val read: Set<ArticleRef> = emptySet(),
    /** Articles kept open, oldest first. */
    val tabs: List<ArticleRef> = emptyList(),
    val folders: List<Folder> = emptyList(),
    /** Marked by the reader, in the order they were marked. */
    val studied: Set<ArticleRef> = emptySet(),
) {
    /** The oldest tab is closed when there are too many. */
    fun openTab(ref: ArticleRef): UserData =
        if (ref in tabs) this else copy(tabs = (tabs + ref).takeLast(TAB_LIMIT))

    fun closeTab(ref: ArticleRef): UserData = copy(tabs = tabs - ref)

    /** A blank or already used name changes nothing. */
    fun createFolder(name: String): UserData {
        val clean = name.trim()
        return if (clean.isEmpty() || folders.any { it.name == clean }) this
        else copy(folders = folders + Folder(clean))
    }

    fun deleteFolder(name: String): UserData = copy(folders = folders.filterNot { it.name == name })

    fun toggleInFolder(name: String, ref: ArticleRef): UserData = copy(
        folders = folders.map {
            if (it.name != name) it
            else it.copy(refs = if (ref in it.refs) it.refs - ref else it.refs + ref)
        }
    )

    fun toggleStudied(ref: ArticleRef): UserData =
        copy(studied = if (ref in studied) studied - ref else studied + ref)

    /** The first unmarked Article after the one marked last, or null when all are marked. */
    fun nextToStudy(lawId: String, articleCount: Int): Int? {
        val done = studied.filter { it.lawId == lawId }.map { it.article }
        val after = done.lastOrNull() ?: 0
        return ((after + 1..articleCount) + (1..after)).firstOrNull { it !in done }
    }


    fun isBookmarked(ref: ArticleRef) = bookmarks.any { it.ref == ref }

    fun toggleBookmark(ref: ArticleRef, now: Long): UserData =
        if (isBookmarked(ref)) copy(bookmarks = bookmarks.filterNot { it.ref == ref })
        else copy(bookmarks = listOf(Bookmark(ref, now)) + bookmarks)

    /** The highlights of one paragraph, in reading order. */
    fun highlightsIn(ref: ArticleRef, paragraph: String): List<Highlight> =
        highlights.filter { it.ref == ref && it.paragraphHash == paragraph.hashCode() }.sortedBy { it.start }

    fun highlightColor(ref: ArticleRef, paragraph: String): Int? = highlightsIn(ref, paragraph).firstOrNull()?.color

    /**
     * Marks characters [start] until [end] of [paragraph]; a null [color] unmarks
     * them. Older highlights keep whatever falls outside that range.
     */
    fun highlight(
        ref: ArticleRef,
        paragraph: String,
        color: Int?,
        now: Long,
        start: Int = 0,
        end: Int = paragraph.length,
    ): UserData {
        val from = start.coerceIn(0, paragraph.length)
        val to = end.coerceIn(from, paragraph.length)
        if (from == to) return this
        val kept = highlights.flatMap { old ->
            if (old.ref != ref || old.paragraphHash != paragraph.hashCode()) return@flatMap listOf(old)
            val range = old.range(paragraph)
            val oldEnd = range.last + 1
            if (oldEnd <= from || range.first >= to) return@flatMap listOf(old)
            listOfNotNull(
                if (range.first < from) old.copy(start = range.first, end = from) else null,
                if (oldEnd > to) old.copy(start = to, end = oldEnd) else null,
            )
        }
        val added = color?.let { Highlight(ref, paragraph.hashCode(), it, now, from, to) }
        return copy(highlights = listOfNotNull(added) + kept)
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
        const val TAB_LIMIT = 12
    }
}

/** A line-per-record text format for [UserData]. */
object UserDataCodec {

    fun encode(data: UserData): String = buildString {
        fun row(vararg fields: Any) = appendLine(fields.joinToString("\t"))
        data.bookmarks.forEach { row("B", it.ref.lawId, it.ref.article, it.savedAt) }
        data.highlights.forEach { row("H", it.ref.lawId, it.ref.article, it.paragraphHash, it.color, it.savedAt, it.start, it.end) }
        data.notes.forEach { row("N", it.ref.lawId, it.ref.article, it.savedAt, escape(it.text)) }
        data.history.forEach { row("V", it.ref.lawId, it.ref.article, it.at) }
        data.read.forEach { row("R", it.lawId, it.article) }
        data.tabs.forEach { row("T", it.lawId, it.article) }
        data.studied.forEach { row("S", it.lawId, it.article) }
        data.folders.forEach { folder ->
            row("D", escape(folder.name))
            folder.refs.forEach { row("M", it.lawId, it.article, escape(folder.name)) }
        }
    }

    /** A damaged line is skipped, so it cannot cost the reader everything else. */
    fun decode(text: String): UserData {
        val bookmarks = mutableListOf<Bookmark>()
        val highlights = mutableListOf<Highlight>()
        val notes = mutableListOf<Note>()
        val history = mutableListOf<Visit>()
        val read = mutableSetOf<ArticleRef>()
        val tabs = mutableListOf<ArticleRef>()
        val studied = mutableSetOf<ArticleRef>()
        val folders = linkedMapOf<String, MutableList<ArticleRef>>()
        for (line in text.lineSequence()) {
            val f = line.split('\t')
            runCatching {
                if (f[0] == "D") {
                    folders.getOrPut(unescape(f[1])) { mutableListOf() }
                    return@runCatching
                }
                val ref = ArticleRef(f[1], f[2].toInt())
                when (f[0]) {
                    "B" -> bookmarks += Bookmark(ref, f[3].toLong())
                    "H" -> highlights += Highlight(
                        ref, f[3].toInt(), f[4].toInt(), f[5].toLong(),
                        f.getOrNull(6)?.toInt() ?: 0, f.getOrNull(7)?.toInt() ?: -1,
                    )
                    "N" -> notes += Note(ref, unescape(f[4]), f[3].toLong())
                    "V" -> history += Visit(ref, f[3].toLong())
                    "R" -> read += ref
                    "T" -> tabs += ref
                    "S" -> studied += ref
                    "M" -> folders.getOrPut(unescape(f[3])) { mutableListOf() } += ref
                }
            }
        }
        return UserData(
            bookmarks, highlights, notes, history, read,
            tabs, folders.map { Folder(it.key, it.value) }, studied,
        )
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
