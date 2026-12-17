package et.hig.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.data.byId
import et.hig.core.ArticleRef
import et.hig.core.UserData

@Composable
fun HomeScreen(
    laws: List<LoadedLaw>,
    userData: UserData,
    actions: Actions,
    onLaw: (String) -> Unit,
    onOpen: (String, Int) -> Unit,
    onCloseTab: (ArticleRef) -> Unit,
) {
    val today = System.currentTimeMillis() / 86_400_000L
    val dayLaw = laws[(today % laws.size).toInt()]
    val dayArticle = dayLaw.law.articles[(today % dayLaw.law.articles.size).toInt()]
    val recent = userData.history.mapNotNull { visit ->
        val law = laws.find { it.info.id == visit.ref.lawId } ?: return@mapNotNull null
        law.law.article(visit.ref.article)?.let { law to it }
    }.take(5)

    // Carry on in the code where an Article was last marked as studied.
    val studyNext = userData.studied.lastOrNull()?.let { last ->
        val law = laws.find { it.info.id == last.lawId } ?: return@let null
        userData.nextToStudy(law.info.id, law.law.articles.size)?.let { law to law.law.article(it)!! }
    }

    Scaffold(topBar = { GreenBar(title = { Text("Law Codes") }) { TextButtonAction(actions) } }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(laws, key = { it.info.id }) { law ->
                val done = userData.studied.count { it.lawId == law.info.id }
                val total = law.law.articles.size
                Column(Modifier.clickable { onLaw(law.info.id) }) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(law.info.shortTitle, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
                        Text(
                            "${law.info.proclamation} · $total Articles" + if (done > 0) " · $done studied" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider()
                }
            }

            item { GoTo(laws, onOpen) }

            if (userData.tabs.isNotEmpty()) {
                item {
                    SectionLabel("Open tabs", Modifier.padding(horizontal = 16.dp))
                    TabStrip(userData.tabs, laws, null, { onOpen(it.lawId, it.article) }, onCloseTab)
                }
            }

            recent.firstOrNull()?.let { (law, article) ->
                item {
                    HomeRow("Continue reading", article.heading, law.info.shortTitle) {
                        onOpen(law.info.id, article.number)
                    }
                }
            }
            studyNext?.let { (law, article) ->
                item {
                    HomeRow("Study next", article.heading, law.info.shortTitle) { onOpen(law.info.id, article.number) }
                }
            }
            item {
                HomeRow("Article of the day", dayArticle.heading, dayLaw.info.shortTitle) {
                    onOpen(dayLaw.info.id, dayArticle.number)
                }
            }

            if (recent.size > 1) {
                item { SectionLabel("Recently opened", Modifier.padding(horizontal = 16.dp)) }
                items(recent.drop(1)) { (law, article) ->
                    HomeRow(null, article.heading, law.info.shortTitle) { onOpen(law.info.id, article.number) }
                }
            }
        }
    }
}

@Composable
private fun HomeRow(label: String?, title: String, detail: String, onClick: () -> Unit) {
    ArticleRow(
        title = AnnotatedString(title),
        supporting = null,
        overline = if (label == null) detail else "$label · $detail",
        onClick = onClick,
    )
    HorizontalDivider()
}

/** Jump straight to an Article of any code. */
@Composable
private fun GoTo(laws: List<LoadedLaw>, onOpen: (String, Int) -> Unit) {
    var lawId by rememberSaveable { mutableStateOf(laws.first().info.id) }
    var text by rememberSaveable { mutableStateOf("") }
    val law = laws.byId(lawId)
    val number = text.toIntOrNull()?.takeIf { law.law.article(it) != null }
    fun go() {
        number?.let {
            text = ""
            onOpen(law.info.id, it)
        }
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LawChips(laws, lawId) { lawId = it }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { new -> text = new.filter(Char::isDigit).take(4) },
                label = { Text("Article number (1–${law.law.articles.size})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { go() }),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { go() }, enabled = number != null) { Text("Go") }
        }
    }
}

/** One chip per code; with [onAll] there is also an "All" chip. */
@Composable
fun LawChips(laws: List<LoadedLaw>, selected: String?, onAll: (() -> Unit)? = null, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onAll != null) FilterChip(selected = selected == null, onClick = onAll, label = { Text("All") })
        laws.forEach { law ->
            FilterChip(
                selected = selected == law.info.id,
                onClick = { onSelect(law.info.id) },
                label = { Text(law.info.shortTitle) },
            )
        }
    }
}

@Composable
fun SettingsScreen(actions: Actions) {
    Scaffold(topBar = { GreenBar(title = { Text("Settings") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            AppearanceControls(actions)
            ListItem(
                headlineContent = { Text("About and sources") },
                leadingContent = { Icon(Icons.Filled.Info, contentDescription = null) },
                modifier = Modifier.clickable(onClick = actions.about),
            )
        }
    }
}
