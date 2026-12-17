package et.hig.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.data.byId
import et.hig.core.ArticleRef
import et.hig.core.Citation
import et.hig.core.Reading
import et.hig.core.SearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val listPadding = PaddingValues(10.dp)
private val listSpacing = Arrangement.spacedBy(2.dp)

@Composable
fun TitlesScreen(
    loaded: LoadedLaw,
    studied: Set<ArticleRef>,
    actions: Actions,
    onBack: () -> Unit,
    onPreamble: () -> Unit,
    onUnit: (Int) -> Unit,
) {
    val units = remember(loaded) { Reading.units(loaded.law) }
    Scaffold(
        topBar = {
            GreenBar(title = { Text(loaded.info.shortTitle) }, onBack = onBack) {
                IconButton(onClick = actions.search) { Icon(Icons.Filled.Search, "Search") }
                TextButtonAction(actions)
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = listPadding,
            verticalArrangement = listSpacing,
        ) {
            item {
                ListItem(
                    headlineContent = { Text("Preface and proclamation") },
                    modifier = Modifier.clickable(onClick = onPreamble).testTag("preamble"),
                )
            }
            units.forEachIndexed { index, unit ->
                if (unit.node !== unit.book && (index == 0 || units[index - 1].book !== unit.book)) {
                    item {
                        Text(
                            "${unit.book.heading.label} ${unit.book.heading.name}",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp, top = 12.dp),
                        )
                    }
                }
                item {
                    val range = unit.node.articleRange
                    val done = unit.articles.count { ArticleRef(loaded.info.id, it) in studied }
                    UnitRow(
                        title = unit.node.heading.label,
                        name = unit.node.heading.name,
                        detail = range?.let { "Articles ${it.first}–${it.last}" }.orEmpty() +
                            if (done > 0) " · $done studied" else "",
                        modifier = Modifier.testTag("unit-$index"),
                    ) { onUnit(index) }
                }
            }
        }
    }
}

/** One Title or Chapter, as a line in a table of contents. */
@Composable
private fun UnitRow(title: String, name: String, detail: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(name, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider()
    }
}

@Composable
fun PreambleScreen(loaded: LoadedLaw, actions: Actions, onBack: () -> Unit) {
    Scaffold(
        topBar = { GreenBar(title = { Text(loaded.info.proclamation) }, onBack = onBack) { TextButtonAction(actions) } },
    ) { padding ->
        SelectionContainer {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(loaded.law.preamble) { block ->
                    val style = actions.settings.bodyStyle()
                    Text(
                        block.text,
                        modifier = Modifier.fillMaxWidth(),
                        style = if (block.isHeading) style.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        else style,
                    )
                }
            }
        }
    }
}

@Composable
fun SearchScreen(laws: List<LoadedLaw>, onOpen: (String, Int) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var only by rememberSaveable { mutableStateOf<String?>(null) }
    val results by produceState<Pair<String, List<SearchHit>>?>(null, query) {
        val asked = query
        delay(200) // wait for a pause in typing
        value = withContext(Dispatchers.Default) { asked to laws.flatMap { it.index.search(asked) } }
    }
    val hits = results?.takeIf { it.first == query && query.isNotBlank() }?.second
        ?.filter { only == null || it.lawId == only }
    val mark = MaterialTheme.colorScheme.secondaryContainer

    Scaffold(topBar = { GreenBar(title = { Text("Search") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Word or Article number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(10.dp).testTag("search-field"),
            )
            Column(Modifier.padding(horizontal = 10.dp)) {
                LawChips(laws, only, onAll = { only = null }) { only = it }
            }
            if (hits != null) {
                Text(
                    if (hits.size == 1) "1 result" else "${hits.size} results",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = listPadding,
                    verticalArrangement = listSpacing,
                ) {
                    items(hits, key = { "${it.lawId}/${it.article}" }) { hit ->
                        val article = laws.byId(hit.lawId).law.article(hit.article) ?: return@items
                        val snippet = buildAnnotatedString {
                            append(hit.snippet)
                            hit.snippetMatches.forEach {
                                addStyle(SpanStyle(background = mark), it.first, it.last + 1)
                            }
                        }
                        Card(onClick = { onOpen(hit.lawId, hit.article) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(article.heading, fontWeight = FontWeight.Bold)
                                Text(
                                    laws.byId(hit.lawId).info.shortTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(snippet, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(topBar = { GreenBar(title = { Text("About") }, onBack = onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(Citation.DISCLAIMER + " This is not a government app and is not legal advice.")
            Text(
                "Where the Amharic and English versions differ, the Amharic prevails " +
                    "(Proclamation No. 3/1995, Article 2(4)). This app has the English text only.",
            )
            Text(
                "Commercial Code: from a copy distributed by abyssinialaw.com. Revised Family Code: from " +
                    "a retyped PDF, not the Gazette, with typing mistakes. Both are left as found; page " +
                    "footers are removed and lines are joined.",
            )
        }
    }
}
