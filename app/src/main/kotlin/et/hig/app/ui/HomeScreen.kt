package et.hig.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.data.byId
import et.hig.core.Article
import et.hig.core.Citation
import et.hig.core.Quiz
import et.hig.core.UserData
import java.util.TimeZone

@Composable
fun HomeScreen(
    laws: List<LoadedLaw>,
    userData: UserData,
    onOpenContents: (String) -> Unit,
    onOpenArticle: (String, Int) -> Unit,
    onAbout: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Hig · ሕግ", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
                        Text("Ethiopian law library", style = MaterialTheme.typography.labelMedium)
                    }
                },
                actions = { IconButton(onClick = onAbout) { Icon(Icons.Outlined.Info, contentDescription = "About") } },
            )
        },
    ) { padding ->
        val primary = laws.first()
        val today = remember {
            val now = System.currentTimeMillis()
            (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { GoToArticle(primary) { onOpenArticle(primary.info.id, it) } }

            userData.history.firstOrNull()?.let { visit ->
                val law = laws.byId(visit.ref.lawId)
                law.law.article(visit.ref.article)?.let { article ->
                    item {
                        ArticleCard("Continue reading", law, article) { onOpenArticle(law.info.id, article.number) }
                    }
                }
            }

            item { SectionLabel("Library") }
            items(laws, key = { it.info.id }) { law ->
                LawCard(law, userData.read.count { it.lawId == law.info.id }) { onOpenContents(law.info.id) }
            }

            item {
                val article = primary.law.articles[Quiz.articleOfTheDay(today, primary.law.articles.size) - 1]
                ArticleCard("Article of the day", primary, article) { onOpenArticle(primary.info.id, article.number) }
            }

            item {
                Text(
                    Citation.DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GoToArticle(law: LoadedLaw, onGo: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val count = law.law.articles.size
    val number = text.toIntOrNull()
    val valid = number != null && number in 1..count
    val go = { if (valid) onGo(number!!) }
    OutlinedTextField(
        value = text,
        onValueChange = { new -> text = new.filter(Char::isDigit).take(4) },
        label = { Text("Go to Article · ${law.info.shortTitle}") },
        supportingText = if (text.isNotEmpty() && !valid) {
            { Text("Enter a number from 1 to $count") }
        } else {
            null
        },
        isError = text.isNotEmpty() && !valid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { go() }),
        trailingIcon = {
            IconButton(onClick = go, enabled = valid, modifier = Modifier.testTag("goto-button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open Article")
            }
        },
        modifier = Modifier.fillMaxWidth().testTag("goto-field"),
    )
}

@Composable
private fun LawCard(law: LoadedLaw, read: Int, onClick: () -> Unit) {
    val total = law.law.articles.size
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("law-${law.info.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(law.info.shortTitle, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
            Text(law.info.proclamation, style = MaterialTheme.typography.bodyMedium)
            Text("${law.law.books.size} Books · $total Articles", style = MaterialTheme.typography.labelMedium)
            LinearProgressIndicator(
                progress = { read.toFloat() / total },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Text("$read of $total Articles opened", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ArticleCard(label: String, law: LoadedLaw, article: Article, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text(article.heading, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif)
            Text(
                article.paragraphs.joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(law.info.shortTitle, style = MaterialTheme.typography.labelSmall)
        }
    }
}
