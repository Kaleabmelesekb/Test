package et.hig.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.data.byId
import et.hig.core.SearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class Results(val query: String, val book: Int, val hits: List<SearchHit>)

@Composable
fun SearchScreen(laws: List<LoadedLaw>, onOpenArticle: (String, Int) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var book by rememberSaveable { mutableIntStateOf(-1) }
    val focus = LocalFocusManager.current
    // Filtering by Book only makes sense while the library holds one law.
    val books = laws.singleOrNull()?.law?.books.orEmpty()

    val results by produceState<Results?>(null, query, book, laws) {
        if (query.isBlank()) {
            value = null
            return@produceState
        }
        delay(200) // wait for a pause in typing
        val asked = query
        val filter = book
        value = withContext(Dispatchers.Default) {
            Results(asked, filter, laws.flatMap { it.index.search(asked, filter.takeIf { b -> b >= 0 }) })
        }
    }
    val current = results?.takeIf { it.query == query && it.book == book }

    Scaffold(topBar = { TopAppBar(title = { Text("Search") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Words, \"a phrase\" or Article number") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("search-field"),
            )
            if (books.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = book == -1, onClick = { book = -1 }, label = { Text("All") })
                    books.forEachIndexed { index, node ->
                        FilterChip(
                            selected = book == index,
                            onClick = { book = index },
                            label = { Text(node.heading.label.lowercase().replaceFirstChar(Char::uppercase)) },
                        )
                    }
                }
            }

            when {
                query.isBlank() -> EmptyState(
                    Icons.Filled.Search,
                    "Search every Article",
                    "All words must appear. Use quotes for an exact phrase, or type a number " +
                        "to open that Article and see where it is mentioned.",
                )

                current == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                current.hits.isEmpty() -> EmptyState(
                    Icons.Filled.SearchOff,
                    "No Article matches",
                    "Try fewer words. Spelling in the law follows the source file exactly.",
                )

                else -> SearchResults(laws, current.hits, onOpenArticle)
            }
        }
    }
}

@Composable
private fun SearchResults(laws: List<LoadedLaw>, hits: List<SearchHit>, onOpenArticle: (String, Int) -> Unit) {
    val mark = MaterialTheme.colorScheme.secondaryContainer
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                if (hits.size == 1) "1 result" else "${hits.size} results",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        items(hits, key = { "${it.lawId}/${it.article}" }) { hit ->
            val article = laws.byId(hit.lawId).law.article(hit.article) ?: return@items
            ArticleRow(
                title = marked(article.heading, hit.headingMatches, mark),
                supporting = marked(hit.snippet, hit.snippetMatches, mark),
                overline = article.path.joinToString(" · ") { it.name },
                onClick = { onOpenArticle(hit.lawId, hit.article) },
            )
            HorizontalDivider()
        }
    }
}
