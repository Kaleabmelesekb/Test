package et.hig.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
import et.hig.core.Quiz
import kotlin.random.Random

private enum class Mode { MENU, QUIZ, CARDS }

private const val QUIZ_LENGTH = 10

/** Self-testing built only from the law's own headings and text. */
@Composable
fun StudyScreen(loaded: LoadedLaw, settings: Settings, onOpenArticle: (String, Int) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(Mode.MENU) }
    var book by rememberSaveable { mutableIntStateOf(-1) }
    var seed by rememberSaveable { mutableIntStateOf(0) }
    val scope = book.takeIf { it >= 0 }
    val open: (Int) -> Unit = { onOpenArticle(loaded.info.id, it) }

    BackHandler(enabled = mode != Mode.MENU) { mode = Mode.MENU }

    fun start(next: Mode) {
        seed = Random.nextInt()
        mode = next
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Study") },
                navigationIcon = { if (mode != Mode.MENU) BackButton { mode = Mode.MENU } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (mode) {
                Mode.MENU -> {
                    SectionLabel("What to study · ${loaded.info.shortTitle}")
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(selected = book == -1, onClick = { book = -1 }, label = { Text("All") })
                        loaded.law.books.forEachIndexed { index, node ->
                            FilterChip(
                                selected = book == index,
                                onClick = { book = index },
                                label = { Text(node.heading.label.lowercase().replaceFirstChar(Char::uppercase)) },
                            )
                        }
                    }
                    ModeCard(
                        "Heading quiz",
                        "$QUIZ_LENGTH questions matching Article numbers with their headings.",
                        "start-quiz",
                    ) { start(Mode.QUIZ) }
                    ModeCard(
                        "Flashcards",
                        "See a heading, recall the rule, then reveal the full text.",
                        "start-cards",
                    ) { start(Mode.CARDS) }
                }

                Mode.QUIZ -> key(seed) { QuizRound(loaded, scope, seed, { start(Mode.QUIZ) }, open) }
                Mode.CARDS -> key(seed) { Flashcards(loaded, scope, seed, settings, open) }
            }
        }
    }
}

@Composable
private fun ModeCard(title: String, body: String, tag: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun QuizRound(
    loaded: LoadedLaw,
    book: Int?,
    seed: Int,
    onAgain: () -> Unit,
    onOpenArticle: (Int) -> Unit,
) {
    val questions = remember(seed) { Quiz.generate(loaded.law, book, QUIZ_LENGTH, Random(seed)) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var chosen by rememberSaveable { mutableIntStateOf(-1) }
    var score by rememberSaveable { mutableIntStateOf(0) }

    if (index >= questions.size) {
        Text("$score / ${questions.size}", style = MaterialTheme.typography.displayMedium)
        Text(
            if (questions.isEmpty()) "Not enough distinct headings here for a quiz." else "Round finished.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Button(onClick = onAgain) { Text("New round") }
        return
    }

    val question = questions[index]
    Text("Question ${index + 1} of ${questions.size}", style = MaterialTheme.typography.labelLarge)
    LinearProgressIndicator(progress = { (index + 1f) / questions.size }, modifier = Modifier.fillMaxWidth())
    Text(question.prompt, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)

    question.options.forEachIndexed { option, label ->
        val answered = chosen >= 0
        val colors = when {
            answered && option == question.correct -> CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            answered && option == chosen -> CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            else -> CardDefaults.cardColors()
        }
        val verdict = when {
            !answered -> ""
            option == question.correct -> "  ✓"
            option == chosen -> "  ✗"
            else -> ""
        }
        Card(
            onClick = {
                if (chosen < 0) {
                    chosen = option
                    if (option == question.correct) score++
                }
            },
            colors = colors,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(label + verdict, Modifier.padding(16.dp)) }
    }

    if (chosen >= 0) {
        TextButton(onClick = { onOpenArticle(question.article) }) { Text("Read Article ${question.article}") }
        Button(
            onClick = {
                index++
                chosen = -1
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (index == questions.lastIndex) "See score" else "Next question") }
    }
}

@Composable
private fun Flashcards(
    loaded: LoadedLaw,
    book: Int?,
    seed: Int,
    settings: Settings,
    onOpenArticle: (Int) -> Unit,
) {
    val deck = remember(seed) {
        val scope = book?.let { loaded.law.books[it].allArticles().toSet() }
        loaded.law.articles.filter { scope == null || it.number in scope }.shuffled(Random(seed))
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    val article = deck[index % deck.size]

    Text("Card ${index % deck.size + 1} of ${deck.size}", style = MaterialTheme.typography.labelLarge)
    Card(onClick = { revealed = !revealed }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Article ${article.number}", style = MaterialTheme.typography.labelLarge)
            Text(article.title, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
            if (revealed) {
                article.paragraphs.forEach { Text(it, style = settings.readingStyle()) }
                if (article.notes.isNotEmpty()) SourceNoteCard(article.notes)
            } else {
                Text("Tap to reveal the text", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { onOpenArticle(article.number) }) { Text("Open Article") }
        Button(
            onClick = {
                index++
                revealed = false
            },
        ) { Text("Next card") }
    }
}
