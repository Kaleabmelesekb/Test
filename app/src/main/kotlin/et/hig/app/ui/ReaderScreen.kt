package et.hig.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.data.bookmarkKey
import et.hig.core.HeadingKind
import et.hig.core.Line
import et.hig.core.Reading
import kotlinx.coroutines.launch

/** A whole Title on one scrolling page. */
@Composable
fun ReaderScreen(
    loaded: LoadedLaw,
    unitIndex: Int,
    startArticle: Int,
    actions: Actions,
    bookmarks: Set<String>,
    onBookmark: (Int) -> Unit,
    onBack: () -> Unit,
    onUnit: (Int) -> Unit,
) {
    val units = remember(loaded) { Reading.units(loaded.law) }
    val unit = units[unitIndex.coerceIn(0, units.lastIndex)]
    val lines = remember(unit) { Reading.lines(loaded.law, unit) }
    // Where each Article begins. The first one keeps the headings above it in view.
    val positions = remember(lines) {
        buildMap {
            lines.forEachIndexed { index, line ->
                if (line is Line.ArticleHead) put(line.article.number, index)
            }
        }
    }
    fun position(article: Int) = if (article == unit.articles.firstOrNull()) 0 else positions[article] ?: 0

    val list = rememberLazyListState(position(startArticle))
    val scope = rememberCoroutineScope()
    val current by remember(lines) {
        derivedStateOf {
            val top = list.firstVisibleItemIndex.coerceIn(0, lines.lastIndex)
            when (val line = lines[top]) {
                is Line.ArticleHead -> line.article.number
                is Line.Body -> line.article.number
                // A heading: the next Article below it.
                is Line.Head -> positions.entries.firstOrNull { it.value > top }?.key
                    ?: unit.articles.first()
            }
        }
    }

    var titleMenu by remember { mutableStateOf(false) }
    var articleSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GreenBar(
                onBack = onBack,
                title = {
                    Box {
                        Row(
                            Modifier.clickable { titleMenu = true }.testTag("title-menu"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${unit.node.heading.label} ${unit.node.heading.name}",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose Title")
                        }
                        DropdownMenu(expanded = titleMenu, onDismissRequest = { titleMenu = false }) {
                            units.forEachIndexed { index, other ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(other.book.heading.label, style = MaterialTheme.typography.labelSmall)
                                            Text("${other.node.heading.label} ${other.node.heading.name}")
                                        }
                                    },
                                    onClick = {
                                        titleMenu = false
                                        onUnit(index)
                                    },
                                )
                            }
                        }
                    }
                },
            ) {
                Row(
                    Modifier.clickable { articleSheet = true }.padding(8.dp).testTag("article-menu"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("$current", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose Article", tint = Color.White)
                }
                TextButtonAction(actions)
            }
        },
    ) { padding ->
        val style = actions.settings.readingStyle()
        val bold = style.copy(fontWeight = FontWeight.Bold)
        SelectionContainer {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                state = list,
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 32.dp),
            ) {
                items(lines) { line ->
                    when (line) {
                        is Line.Head -> {
                            val top = line.heading.kind <= HeadingKind.TITLE
                            Text(
                                "${line.heading.label}. ${line.heading.name}",
                                style = if (line.heading.kind == HeadingKind.SECTION) style else bold,
                                color = if (line.heading.kind == HeadingKind.BOOK) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.primary,
                                textAlign = if (top) TextAlign.Center else TextAlign.Start,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            )
                        }

                        is Line.ArticleHead -> {
                            val article = line.article
                            val saved = bookmarkKey(loaded.info.id, article.number) in bookmarks
                            Column(Modifier.padding(top = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        article.heading,
                                        style = bold,
                                        modifier = Modifier.weight(1f).testTag("article-${article.number}"),
                                    )
                                    IconButton(
                                        onClick = { onBookmark(article.number) },
                                        modifier = Modifier.testTag("bookmark-${article.number}"),
                                    ) {
                                        Icon(
                                            if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = if (saved) "Remove bookmark" else "Bookmark",
                                        )
                                    }
                                }
                                article.notes.forEach {
                                    Text(
                                        "Note (not part of the law): $it",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        is Line.Body -> Text(
                            line.text,
                            style = style,
                            modifier = Modifier.padding(start = (line.level * 22).dp, top = 4.dp),
                        )
                    }
                }
            }
        }
    }

    if (articleSheet) {
        ModalBottomSheet(onDismissRequest = { articleSheet = false }) {
            LazyColumn(Modifier.navigationBarsPadding()) {
                items(unit.articles) { number ->
                    Text(
                        loaded.law.article(number)!!.heading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                articleSheet = false
                                scope.launch { list.scrollToItem(position(number)) }
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}
