package et.hig.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.data.byId
import et.hig.core.ArticleRef
import et.hig.core.UserData

private val cardColours = listOf(
    Color(0xFF0B5D1E) to Color(0xFF083D0E),
    Color(0xFF7A4B00) to Color(0xFF4A2C00),
    Color(0xFF0D4F73) to Color(0xFF062F47),
    Color(0xFF6B2150) to Color(0xFF3F1130),
)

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

    Scaffold(topBar = { GreenBar(title = { Text("LAW CODES") }) { TextButtonAction(actions) } }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { GoTo(laws, onOpen) }

            recent.firstOrNull()?.let { (law, article) ->
                item {
                    Feature("CONTINUE READING", article.heading, law.info.shortTitle) {
                        onOpen(law.info.id, article.number)
                    }
                }
            }

            if (userData.tabs.isNotEmpty()) {
                item {
                    SectionLabel("Open tabs")
                    TabStrip(userData.tabs, laws, null, { onOpen(it.lawId, it.article) }, onCloseTab)
                }
            }

            // Carry on in the code where an Article was last marked as studied.
            userData.studied.lastOrNull()?.let { last ->
                val law = laws.find { it.info.id == last.lawId } ?: return@let
                val next = userData.nextToStudy(law.info.id, law.law.articles.size) ?: return@let
                item {
                    Feature("STUDY NEXT", law.law.article(next)!!.heading, law.info.shortTitle) {
                        onOpen(law.info.id, next)
                    }
                }
            }

            item { SectionLabel("Codes") }
            items(laws, key = { it.info.id }) { law ->
                val read = userData.studied.count { it.lawId == law.info.id }
                val total = law.law.articles.size
                val colours = cardColours[laws.indexOf(law) % cardColours.size]
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(colours.first, colours.second)))
                        .clickable { onLaw(law.info.id) }
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        law.info.shortTitle.uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text("${law.info.proclamation} · $total Articles", color = Color.White.copy(alpha = 0.85f))
                    LinearProgressIndicator(
                        progress = { read.toFloat() / total },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = Color(0xFFFFD54F),
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                    Text("$read of $total studied", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }

            item {
                Feature("ARTICLE OF THE DAY", dayArticle.heading, dayLaw.info.shortTitle) {
                    onOpen(dayLaw.info.id, dayArticle.number)
                }
            }

            if (recent.size > 1) {
                item { SectionLabel("Recently opened") }
                items(recent.drop(1)) { (law, article) ->
                    Feature(null, article.heading, law.info.shortTitle) { onOpen(law.info.id, article.number) }
                }
            }
        }
    }
}

@Composable
private fun Feature(label: String?, title: String, detail: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (label != null) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
    }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    Scaffold(topBar = { GreenBar(title = { Text("SETTINGS") }) }) { padding ->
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
