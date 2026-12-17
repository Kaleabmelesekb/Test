package et.hig.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.core.ArticleRef
import et.hig.core.Export
import et.hig.core.Folder
import et.hig.core.UserData

private data class Saved(val key: String, val ref: ArticleRef, val text: String?, val color: Int? = null)

private val tabNames = listOf("Bookmarks", "Highlights", "Notes", "History", "Folders")

@Composable
fun SavedScreen(
    laws: List<LoadedLaw>,
    userData: UserData,
    onClearHistory: () -> Unit,
    onDeleteFolder: (String) -> Unit,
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
                "h${h.ref}${h.paragraphHash}:${h.start}",
                h.ref,
                paragraph?.substring(h.range(paragraph)) ?: "The wording of this paragraph has changed since you highlighted it.",
                h.color,
            )
        }
        2 -> userData.notes.map { Saved("n${it.ref}", it.ref, it.text) }
        4 -> emptyList()
        else -> userData.history.map { Saved("v${it.ref}", it.ref, null) }
    }

    Scaffold(
        topBar = {
            GreenBar(title = { Text("Saved") }) {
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
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
                tabNames.forEachIndexed { index, name ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(name, maxLines = 1) })
                }
            }
            if (tab == 4) {
                Folders(laws, userData.folders, onDeleteFolder, onOpenArticle)
            } else if (entries.isEmpty()) {
                EmptyState(
                    Icons.Filled.Bookmarks,
                    "Nothing here yet",
                    when (tab) {
                        0 -> "Tap the bookmark on an Article to keep it here."
                        1 -> "Press and hold a word, drag to select, then pick a colour."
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
private fun Folders(
    laws: List<LoadedLaw>,
    folders: List<Folder>,
    onDelete: (String) -> Unit,
    onOpenArticle: (String, Int) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    if (folders.isEmpty()) {
        EmptyState(Icons.Filled.Folder, "No folders yet", "Tap an Article heading and choose Add to folder.")
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        folders.forEach { folder ->
            item(key = "folder-${folder.name}") {
                ListItem(
                    headlineContent = { Text(folder.name) },
                    supportingContent = {
                        Text(if (folder.refs.size == 1) "1 Article" else "${folder.refs.size} Articles")
                    },
                    leadingContent = { Icon(Icons.Filled.Folder, contentDescription = null) },
                    trailingContent = {
                        Row {
                            IconButton(
                                onClick = {
                                    val byId = laws.associate { it.info.id to (it.info to it.law) }
                                    shareText(context, folder.name, Export.folder(folder, byId))
                                },
                            ) { Icon(Icons.Filled.Share, contentDescription = "Share folder") }
                            IconButton(onClick = { deleting = folder.name }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete folder")
                            }
                        }
                    },
                    modifier = Modifier.clickable { open = if (open == folder.name) null else folder.name },
                )
                HorizontalDivider()
            }
            if (open == folder.name) {
                items(folder.refs, key = { "${folder.name}/$it" }) { ref ->
                    val law = laws.find { it.info.id == ref.lawId } ?: return@items
                    val article = law.law.article(ref.article) ?: return@items
                    ArticleRow(
                        title = AnnotatedString(article.heading),
                        supporting = null,
                        overline = law.info.shortTitle,
                        onClick = { onOpenArticle(ref.lawId, ref.article) },
                        modifier = Modifier.padding(start = 24.dp),
                    )
                }
            }
        }
    }
    deleting?.let { name ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete folder?") },
            text = { Text("\"$name\" will be removed. The Articles themselves are not affected.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(name)
                        deleting = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ColorDot(color: Int) {
    Box(Modifier.size(16.dp).background(HighlightColors[color.coerceIn(0, HighlightColors.lastIndex)], CircleShape))
}
