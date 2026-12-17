package et.hig.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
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

/** A white card with a green capital title, the look of every list. */
@Composable
private fun ListCard(title: String, detail: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val listPadding = PaddingValues(10.dp)
private val listSpacing = Arrangement.spacedBy(8.dp)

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
            GreenBar(title = { Text(loaded.info.shortTitle.uppercase()) }, onBack = onBack) {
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
            item { ListCard("PREFACE AND PROCLAMATION", modifier = Modifier.testTag("preamble"), onClick = onPreamble) }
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
                    val articles = unit.articles
                    val done = articles.count { ArticleRef(loaded.info.id, it) in studied }
                    UnitCard(
                        number = 1 + units.take(index).count { it.book === unit.book },
                        title = unit.node.heading.label,
                        name = unit.node.heading.name,
                        detail = range?.let { "Articles ${it.first}–${it.last}" }.orEmpty() +
                            if (done > 0) " · $done studied" else "",
                        progress = if (articles.isEmpty()) 0f else done.toFloat() / articles.size,
                        modifier = Modifier.testTag("unit-$index"),
                    ) { onUnit(index) }
                }
            }
        }
    }
}

/** A numbered card for one Title or Chapter. */
@Composable
private fun UnitCard(
    number: Int,
    title: String,
    name: String,
    detail: String,
    progress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$number",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(name, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodySmall)
                if (progress > 0f) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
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

    Scaffold(topBar = { GreenBar(title = { Text("SEARCH") }) }) { padding ->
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
    Scaffold(topBar = { GreenBar(title = { Text("ABOUT") }, onBack = onBack) }) { padding ->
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
