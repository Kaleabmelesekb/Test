package et.hig.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.tts.Speaker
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

    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }
    val side = Modifier.padding(horizontal = 16.dp)

    Column(Modifier.fillMaxSize()) {
        // The status bar icons are white on every screen.
        Box(Modifier.fillMaxWidth().background(BarGreen).windowInsetsTopHeight(WindowInsets.statusBars))
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(side.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "የኢትዮጵያ ሕግ",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Ethiopian Laws",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    TextButtonAction(actions)
                }
            }
            item {
                Card(onClick = actions.search, modifier = side.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Search, contentDescription = null)
                        Text(
                            "Search words or an Article number",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { Heading("LAW CODES", side) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(laws) { index, law ->
                        BookCover(
                            law = law,
                            colour = coverColours[index % coverColours.size],
                            read = userData.read.count { it.lawId == law.info.id },
                            onClick = { onLaw(law.info.id) },
                        )
                    }
                }
            }

            recent.firstOrNull()?.let { (law, article) ->
                item {
                    Card(modifier = side.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Heading("CONTINUE STUDYING")
                            Text(
                                "${law.info.shortTitle} • ${article.heading}",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Serif,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = {
                                        if (speaker.isSpeaking) {
                                            speaker.stop()
                                        } else if (!speaker.speak(listOf(article.heading) + article.paragraphs)) {
                                            Toast.makeText(context, "Read-aloud is not available", Toast.LENGTH_LONG)
                                                .show()
                                        }
                                    },
                                ) { Text(if (speaker.isSpeaking) "Stop" else "Listen") }
                                Spacer(Modifier.weight(1f))
                                Button(onClick = { onOpen(law.info.id, article.number) }) { Text("Resume →") }
                            }
                        }
                    }
                }
            }

            item {
                Row(side.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SmallCard(
                        label = "ARTICLE OF THE DAY",
                        title = dayArticle.heading,
                        detail = dayArticle.paragraphs.firstOrNull().orEmpty(),
                        action = "Read Article",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) { onOpen(dayLaw.info.id, dayArticle.number) }
                    SmallCard(
                        label = "MY NOTES",
                        title = count(userData.bookmarks.size, "bookmark") + " • " + count(userData.notes.size, "note"),
                        detail = count(userData.highlights.size, "highlight") + " • " +
                            count(userData.folders.size, "folder"),
                        action = "Manage",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = actions.saved,
                    )
                }
            }

            if (userData.tabs.isNotEmpty()) {
                item {
                    Heading("OPEN TABS", side)
                    TabStrip(userData.tabs, laws, null, { onOpen(it.lawId, it.article) }, onCloseTab)
                }
            }
            studyNext?.let { (law, article) ->
                item {
                    HomeRow("Study next", article.heading, law.info.shortTitle) { onOpen(law.info.id, article.number) }
                }
            }
            if (recent.size > 1) {
                item { Heading("RECENTLY OPENED", side) }
                items(recent.drop(1)) { (law, article) ->
                    HomeRow(null, article.heading, law.info.shortTitle) { onOpen(law.info.id, article.number) }
                }
            }
        }
    }
}

private val coverColours = listOf(Color(0xFF1F4A3C), Color(0xFF5E1F2D), Color(0xFF1E2C45), Color(0xFF4A3520))
private val coverGold = Color(0xFFE3C27A)

private fun count(number: Int, word: String) = if (number == 1) "1 $word" else "$number ${word}s"

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/** A code shown as the cover of a bound book. */
@Composable
private fun BookCover(law: LoadedLaw, colour: Color, read: Int, onClick: () -> Unit) {
    val total = law.law.articles.size
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = colour, contentColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier.width(172.dp).height(250.dp),
    ) {
        Row(Modifier.fillMaxSize()) {
            // The spine.
            Box(Modifier.width(9.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.25f)))
            Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    law.info.shortTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = coverGold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 20.dp),
                )
                Text(
                    law.info.proclamation,
                    style = MaterialTheme.typography.bodySmall,
                    color = coverGold.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.weight(1f))
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Rounded up, so one opened Article does not show as nothing.
                    Text("${(read * 100 + total - 1) / total}% read", style = MaterialTheme.typography.labelMedium)
                    LinearProgressIndicator(
                        progress = { read.toFloat() / total },
                        modifier = Modifier.fillMaxWidth(),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                    Text("$total Articles", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SmallCard(
    label: String,
    title: String,
    detail: String,
    action: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(label)
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Serif,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
