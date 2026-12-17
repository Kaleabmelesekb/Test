package et.hig.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.core.ArticleRef
import et.hig.core.Export
import et.hig.core.UserData

private data class Saved(val key: String, val ref: ArticleRef, val text: String?, val color: Int? = null)

private val tabNames = listOf("Bookmarks", "Highlights", "Notes", "History")

@Composable
fun SavedScreen(
    laws: List<LoadedLaw>,
    userData: UserData,
    onClearHistory: () -> Unit,
    onOpenArticle: (String, Int) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    fun article(ref: ArticleRef) = laws.find { it.info.id == ref.lawId }?.law?.article(ref.article)

    val entries: List<Saved> = when (tab) {
        0 -> userData.bookmarks.map { Saved("b${it.ref}", it.ref, null) }
        1 -> userData.highlights.map { h ->
            val paragraph = article(h.ref)?.paragraphs?.find { it.hashCode() == h.paragraphHash }
            Saved(
                "h${h.ref}${h.paragraphHash}",
                h.ref,
                paragraph ?: "The wording of this paragraph has changed since you highlighted it.",
                h.color,
            )
        }
        2 -> userData.notes.map { Saved("n${it.ref}", it.ref, it.text) }
        else -> userData.history.map { Saved("v${it.ref}", it.ref, null) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved") },
                actions = {
                    if (tab == 3 && userData.history.isNotEmpty()) {
                        IconButton(onClick = onClearHistory) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear history")
                        }
                    }
                    IconButton(
                        onClick = {
                            val byId = laws.associate { it.info.id to (it.info to it.law) }
                            shareText(context, "My notes from Hig", Export.text(userData, byId))
                        },
                    ) { Icon(Icons.Filled.Share, contentDescription = "Export bookmarks, highlights and notes") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                tabNames.forEachIndexed { index, name ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(name, maxLines = 1) })
                }
            }
            if (entries.isEmpty()) {
                EmptyState(
                    Icons.Filled.Bookmarks,
                    "Nothing here yet",
                    when (tab) {
                        0 -> "Tap the bookmark on an Article to keep it here."
                        1 -> "Press and hold a paragraph to highlight it."
                        2 -> "Add a note from the menu of an Article."
                        else -> "Articles you open are listed here."
                    },
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(entries, key = { it.key }) { entry ->
                        val found = article(entry.ref) ?: return@items
                        ArticleRow(
                            title = AnnotatedString(found.heading),
                            supporting = entry.text?.let { AnnotatedString(it) },
                            overline = laws.find { it.info.id == entry.ref.lawId }?.info?.shortTitle,
                            onClick = { onOpenArticle(entry.ref.lawId, entry.ref.article) },
                            trailing = { entry.color?.let { ColorDot(it) } },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorDot(color: Int) {
    Box(Modifier.size(16.dp).background(HighlightColors[color.coerceIn(0, HighlightColors.lastIndex)], CircleShape))
}
