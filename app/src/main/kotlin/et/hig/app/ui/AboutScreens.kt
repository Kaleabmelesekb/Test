package et.hig.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import et.hig.app.AppViewModel
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
import et.hig.core.Citation
import et.hig.core.SourcePage
import kotlinx.coroutines.launch

@Composable
fun AboutScreen(
    laws: List<LoadedLaw>,
    onBack: () -> Unit,
    onOpenNotes: (String) -> Unit,
    onOpenSource: (String) -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text("About") }, navigationIcon = { BackButton(onBack) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel("Not an official publication")
            Text(
                Citation.DISCLAIMER + " This app is not produced or endorsed by any government body " +
                    "and is not legal advice.",
            )
            Text(
                "The Federal Negarit Gazette is published in Amharic and English. Where the two differ, " +
                    "the Amharic prevails (Proclamation No. 3/1995, Article 2(4)). This app carries the " +
                    "English text only.",
            )

            SectionLabel("Where the text comes from")
            Text(
                "The text is converted by script from a copy distributed by abyssinialaw.com. Wording, " +
                    "spelling and punctuation are left as found, including mistakes. Page footers and page " +
                    "numbers are removed, wrapped lines are joined into paragraphs, and indentation is added. " +
                    "The file's closing contents list is replaced by the app's own, and can still be read " +
                    "in the source pages.",
            )

            SectionLabel("Privacy")
            Text(
                "The app cannot use the internet. Your notes stay on this phone (and in your phone's own " +
                    "backup, if you use it) unless you share them.",
            )

            laws.forEach { law ->
                SectionLabel(law.info.title)
                Text(law.info.proclamation, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { onOpenNotes(law.info.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Problems found in the source file")
                }
                OutlinedButton(onClick = { onOpenSource(law.info.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Read the source file, page by page")
                }
            }
        }
    }
}

/** Every Article with an editorial note, so each can be checked against the Gazette. */
@Composable
fun SourceNotesScreen(loaded: LoadedLaw, onBack: () -> Unit, onOpenArticle: (Int) -> Unit) {
    val noted = loaded.law.articles.filter { it.notes.isNotEmpty() }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Check against the Gazette") }, navigationIcon = { BackButton(onBack) }) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                Text(
                    "${noted.size} Articles have something in the source file worth checking. " +
                        "Nothing in them has been changed. This list is not exhaustive: it comes from " +
                        "automatic checks, not a proofreading against the Gazette.",
                    modifier = Modifier.padding(16.dp),
                )
            }
            items(noted, key = { it.number }) { article ->
                ArticleRow(
                    title = AnnotatedString(article.heading),
                    supporting = AnnotatedString(article.notes.joinToString(" ")),
                    overline = null,
                    onClick = { onOpenArticle(article.number) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun PreambleScreen(loaded: LoadedLaw, settings: Settings, onBack: () -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(loaded.info.proclamation) }, navigationIcon = { BackButton(onBack) }) },
    ) { padding ->
        SelectionContainer {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(loaded.law.preamble) { block ->
                    Text(
                        block.text,
                        style = if (block.isHeading) settings.readingStyle().copy(fontWeight = FontWeight.Bold)
                        else settings.readingStyle(),
                    )
                }
            }
        }
    }
}

/** The supplied file as it is, so anything in the app can be checked against it. */
@Composable
fun SourceScreen(loaded: LoadedLaw, startPage: String, viewModel: AppViewModel, onBack: () -> Unit) {
    val pages by produceState<List<SourcePage>?>(null, loaded) { value = viewModel.sourcePages(loaded.info.id) }
    val loadedPages = pages
    if (loadedPages == null) {
        CircularProgressIndicator(Modifier.padding(32.dp))
    } else {
        SourcePager(loadedPages, startPage, onBack)
    }
}

@Composable
private fun SourcePager(pages: List<SourcePage>, startPage: String, onBack: () -> Unit) {
    val start = pages.indexOfFirst { it.label == startPage }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { pages.size }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Source file · page ${pages[pager.currentPage].label}") },
                navigationIcon = { BackButton(onBack) },
            )
        },
        bottomBar = {
            BottomAppBar {
                TextButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    enabled = pager.currentPage > 0,
                ) { Text("Previous") }
                Text(
                    "Line-end hyphen marks show as “-”",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                )
                TextButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    enabled = pager.currentPage < pages.lastIndex,
                ) { Text("Next") }
            }
        },
    ) { padding ->
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().padding(padding)) { index ->
            SelectionContainer {
                Text(
                    pages[index].text.replace("\r", "").replace('\u0002', '-'),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                )
            }
        }
    }
}
