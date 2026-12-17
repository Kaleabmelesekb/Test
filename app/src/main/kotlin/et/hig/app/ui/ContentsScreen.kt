package et.hig.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.core.Article
import et.hig.core.ArticleRef
import et.hig.core.Law
import et.hig.core.TocNode
import et.hig.core.UserData

private sealed interface Entry {
    val key: String

    data class Head(override val key: String, val node: TocNode, val depth: Int, val open: Boolean) : Entry
    data class Item(override val key: String, val article: Article, val depth: Int) : Entry
}

/** The tree as a flat list, showing what is under each open heading. */
private fun flatten(law: Law, nodes: List<TocNode>, prefix: String, depth: Int, open: List<String>): List<Entry> =
    nodes.flatMapIndexed { index, node ->
        val key = "$prefix$index/"
        val isOpen = key in open
        buildList {
            add(Entry.Head(key, node, depth, isOpen))
            if (isOpen) {
                node.articles.forEach { add(Entry.Item("article-$it", law.article(it)!!, depth + 1)) }
                addAll(flatten(law, node.children, key, depth + 1, open))
            }
        }
    }

@Composable
fun ContentsScreen(
    loaded: LoadedLaw,
    userData: UserData,
    onBack: () -> Unit,
    onOpenPreamble: () -> Unit,
    onOpenArticle: (Int) -> Unit,
) {
    // Books start open, so the Titles are visible at once.
    var open by rememberSaveable {
        mutableStateOf(ArrayList(loaded.law.books.indices.map { "$it/" }))
    }
    val entries = remember(loaded, open) { flatten(loaded.law, loaded.law.books, "", 0, open) }
    val bookmarked = remember(userData.bookmarks) { userData.bookmarks.map { it.ref }.toSet() }

    Scaffold(
        topBar = { TopAppBar(title = { Text(loaded.info.shortTitle) }, navigationIcon = { BackButton(onBack) }) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                ArticleRow(
                    title = AnnotatedString("Preface and Proclamation"),
                    supporting = AnnotatedString(loaded.info.proclamation),
                    overline = null,
                    onClick = onOpenPreamble,
                    modifier = Modifier.testTag("preamble"),
                )
                HorizontalDivider()
            }
            items(entries, key = { it.key }) { entry ->
                when (entry) {
                    is Entry.Head -> HeadingRow(entry) {
                        open = ArrayList(if (entry.open) open - entry.key else open + entry.key)
                    }

                    is Entry.Item -> {
                        val ref = ArticleRef(loaded.info.id, entry.article.number)
                        ArticleEntry(entry, ref in userData.read, ref in bookmarked) {
                            onOpenArticle(entry.article.number)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadingRow(entry: Entry.Head, onToggle: () -> Unit) {
    val heading = entry.node.heading
    Column {
        if (entry.depth == 0) HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (entry.open) "Collapse" else "Expand", onClick = onToggle)
                .padding(start = (16 + entry.depth * 14).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val range = entry.node.articleRange
                Text(
                    heading.label + (range?.let { "  ·  Arts. ${it.first}–${it.last}" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    heading.name,
                    style = if (entry.depth == 0) MaterialTheme.typography.titleMedium
                    else MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Serif,
                    fontWeight = if (entry.depth < 2) FontWeight.Bold else FontWeight.Medium,
                )
            }
            Icon(if (entry.open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
        }
    }
}

@Composable
private fun ArticleEntry(entry: Entry.Item, read: Boolean, bookmarked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (16 + entry.depth * 14).dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            entry.article.number.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(38.dp),
        )
        Text(entry.article.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (bookmarked) {
            Icon(Icons.Filled.Bookmark, contentDescription = "Bookmarked", Modifier.size(18.dp))
        }
        if (read) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Filled.Check,
                contentDescription = "Opened",
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
