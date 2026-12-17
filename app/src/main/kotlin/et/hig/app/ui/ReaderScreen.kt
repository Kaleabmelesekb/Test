package et.hig.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import et.hig.app.AppViewModel
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
import et.hig.app.tts.Speaker
import et.hig.core.Article
import et.hig.core.ArticleRef
import et.hig.core.Citation
import et.hig.core.CrossReferences
import et.hig.core.Layout
import et.hig.core.UserData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    loaded: LoadedLaw,
    start: Int,
    settings: Settings,
    userData: UserData,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenArticle: (Int) -> Unit,
    onOpenContents: () -> Unit,
    onOpenSource: (String) -> Unit,
) {
    val articles = loaded.law.articles
    val pager = rememberPagerState(initialPage = (start - 1).coerceIn(0, articles.lastIndex)) { articles.size }
    val article = articles[pager.currentPage]
    val ref = ArticleRef(loaded.info.id, article.number)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = remember { Speaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(pager.settledPage) {
        speaker.stop()
        // Counted as opened only after a moment, so swiping past does not count.
        delay(1200)
        viewModel.visit(ArticleRef(loaded.info.id, articles[pager.settledPage].number))
    }

    var menuOpen by remember { mutableStateOf(false) }
    var noteOpen by rememberSaveable { mutableStateOf(false) }
    var jumpOpen by rememberSaveable { mutableStateOf(false) }
    var textOpen by rememberSaveable { mutableStateOf(false) }
    var preview by rememberSaveable { mutableStateOf<Int?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }

    val bookmarked = userData.isBookmarked(ref)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Article ${article.number}", style = MaterialTheme.typography.titleLarge)
                        Text(loaded.info.shortTitle, style = MaterialTheme.typography.labelMedium)
                    }
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { viewModel.toggleBookmark(ref) }) {
                        Icon(
                            if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (bookmarked) "Remove bookmark" else "Bookmark",
                        )
                    }
                    IconButton(
                        onClick = {
                            if (speaker.isSpeaking) {
                                speaker.stop()
                            } else if (!speaker.speak(listOf(article.heading) + article.paragraphs)) {
                                Toast.makeText(context, "Read-aloud is not available on this phone", Toast.LENGTH_LONG)
                                    .show()
                            }
                        },
                    ) {
                        Icon(
                            if (speaker.isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (speaker.isSpeaking) "Stop reading" else "Read aloud",
                        )
                    }
                    IconButton(onClick = { textOpen = true }) {
                        Icon(Icons.Filled.FormatSize, contentDescription = "Text appearance")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            fun close(action: () -> Unit) = {
                                menuOpen = false
                                action()
                            }
                            DropdownMenuItem(
                                text = { Text("Share with citation") },
                                onClick = close {
                                    shareText(
                                        context,
                                        Citation.of(loaded.info, article),
                                        Citation.shareText(loaded.info, article),
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Copy with citation") },
                                onClick = close { copyText(context, Citation.shareText(loaded.info, article)) },
                            )
                            DropdownMenuItem(
                                text = { Text("Add or edit my note") },
                                onClick = close { noteOpen = true },
                            )
                            DropdownMenuItem(text = { Text("Go to Article…") }, onClick = close { jumpOpen = true })
                            DropdownMenuItem(
                                text = { Text("Check the source page") },
                                onClick = close { onOpenSource(article.firstPage) },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar {
                TextButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    enabled = pager.currentPage > 0,
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                    Text("Previous")
                }
                Text(
                    "${article.number} of ${articles.size}",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clickable { jumpOpen = true },
                )
                TextButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    enabled = pager.currentPage < articles.lastIndex,
                ) {
                    Text("Next")
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        },
    ) { padding ->
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().padding(padding)) { page ->
            ArticlePage(
                article = articles[page],
                ref = ArticleRef(loaded.info.id, articles[page].number),
                articleCount = articles.size,
                settings = settings,
                userData = userData,
                onReference = { preview = it },
                onSelect = { selected = it },
                onEditNote = { noteOpen = true },
                onOpenContents = onOpenContents,
                onOpenSource = onOpenSource,
            )
        }
    }

    if (noteOpen) {
        NoteDialog(
            initial = userData.note(ref)?.text.orEmpty(),
            onDismiss = { noteOpen = false },
            onSave = {
                viewModel.setNote(ref, it)
                noteOpen = false
            },
        )
    }

    if (jumpOpen) {
        JumpDialog(
            count = articles.size,
            onDismiss = { jumpOpen = false },
            onJump = {
                jumpOpen = false
                scope.launch { pager.scrollToPage(it - 1) }
            },
        )
    }

    if (textOpen) {
        ModalBottomSheet(onDismissRequest = { textOpen = false }) {
            TextSettings(
                settings,
                viewModel::updateSettings,
                Modifier.padding(horizontal = 20.dp).navigationBarsPadding(),
            )
        }
    }

    preview?.let { loaded.law.article(it) }?.let { target ->
        ModalBottomSheet(onDismissRequest = { preview = null }) {
            Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding()) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(target.heading, style = MaterialTheme.typography.titleLarge)
                    target.paragraphs.forEach {
                        Text(it, style = settings.readingStyle(), modifier = Modifier.padding(top = 10.dp))
                    }
                    if (target.notes.isNotEmpty()) {
                        SourceNoteCard(target.notes, Modifier.padding(top = 12.dp))
                    }
                }
                Button(
                    onClick = {
                        preview = null
                        onOpenArticle(target.number)
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                ) { Text("Open Article ${target.number}") }
            }
        }
    }

    selected?.let { paragraph ->
        ParagraphSheet(
            highlighted = userData.highlightColor(ref, paragraph) != null,
            onDismiss = { selected = null },
            onHighlight = {
                viewModel.highlight(ref, paragraph, it)
                selected = null
            },
            onCopy = {
                copyText(context, Citation.paragraphText(loaded.info, article, paragraph))
                selected = null
            },
            onShare = {
                shareText(
                    context,
                    Citation.of(loaded.info, article),
                    Citation.paragraphText(loaded.info, article, paragraph),
                )
                selected = null
            },
        )
    }
}

@Composable
private fun ArticlePage(
    article: Article,
    ref: ArticleRef,
    articleCount: Int,
    settings: Settings,
    userData: UserData,
    onReference: (Int) -> Unit,
    onSelect: (String) -> Unit,
    onEditNote: () -> Unit,
    onOpenContents: () -> Unit,
    onOpenSource: (String) -> Unit,
) {
    val levels = remember(article) { Layout.indentLevels(article.paragraphs) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Open contents", onClick = onOpenContents),
            ) {
                article.path.forEach {
                    Text(
                        "${it.label} · ${it.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Text(
                article.heading,
                style = settings.readingStyle().copy(
                    fontSize = settings.readingStyle().fontSize * 1.25f,
                    lineHeight = settings.readingStyle().lineHeight * 1.2f,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).testTag("article-heading-${article.number}"),
            )
            Text(
                "Source file page ${article.pageRange}  ·  check",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { onOpenSource(article.firstPage) }.padding(vertical = 6.dp),
            )
            if (article.notes.isNotEmpty()) {
                SourceNoteCard(article.notes, Modifier.padding(vertical = 8.dp))
            }
        }
        itemsIndexed(article.paragraphs) { index, paragraph ->
            Paragraph(
                text = paragraph,
                level = levels[index],
                current = article.number,
                articleCount = articleCount,
                color = userData.highlightColor(ref, paragraph),
                settings = settings,
                onReference = onReference,
                onSelect = onSelect,
            )
        }
        item {
            userData.note(ref)?.let { note ->
                Card(onClick = onEditNote, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("My note", style = MaterialTheme.typography.labelLarge)
                        Text(note.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Text(
                "Press and hold a paragraph to highlight, copy or share it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            )
        }
    }
}

@Composable
private fun Paragraph(
    text: String,
    level: Int,
    current: Int,
    articleCount: Int,
    color: Int?,
    settings: Settings,
    onReference: (Int) -> Unit,
    onSelect: (String) -> Unit,
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val openReference by rememberUpdatedState(onReference)
    val annotated = remember(text, settings.linkReferences, linkColor) {
        buildAnnotatedString {
            var at = 0
            if (settings.linkReferences) {
                CrossReferences.find(text, articleCount).filter { it.article != current }.forEach { reference ->
                    append(text.substring(at, reference.range.first))
                    val link = LinkAnnotation.Clickable(
                        tag = "article-${reference.article}",
                        styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                        linkInteractionListener = { openReference(reference.article) },
                    )
                    withLink(link) { append(text.substring(reference.range.first, reference.range.last + 1)) }
                    at = reference.range.last + 1
                }
            }
            append(text.substring(at))
        }
    }
    val background = color?.let { HighlightColors[it.coerceIn(0, HighlightColors.lastIndex)].copy(alpha = 0.35f) }
    Text(
        annotated,
        style = settings.readingStyle(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (level * 22).dp, top = 4.dp, bottom = 4.dp)
            .then(if (background != null) Modifier.background(background, RoundedCornerShape(6.dp)) else Modifier)
            .combinedClickable(
                onClick = {},
                onLongClickLabel = "Highlight, copy or share",
                onLongClick = { onSelect(text) },
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

@Composable
private fun ParagraphSheet(
    highlighted: Boolean,
    onDismiss: () -> Unit,
    onHighlight: (Int?) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                HighlightColors.forEachIndexed { index, swatch ->
                    Box(
                        Modifier
                            .size(44.dp)
                            .background(swatch, CircleShape)
                            .clickable { onHighlight(index) }
                            .semantics { contentDescription = "Highlight ${HighlightNames[index]}" },
                    )
                }
                Spacer(Modifier.width(4.dp))
                if (highlighted) {
                    TextButton(onClick = { onHighlight(null) }, modifier = Modifier.align(Alignment.CenterVertically)) {
                        Text("Remove")
                    }
                }
            }
            ListItem(
                headlineContent = { Text("Copy paragraph with citation") },
                leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onCopy),
            )
            ListItem(
                headlineContent = { Text("Share paragraph") },
                leadingContent = { Icon(Icons.Filled.Share, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onShare),
            )
        }
    }
}

@Composable
private fun NoteDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("My note") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                minLines = 4,
                maxLines = 10,
                supportingText = { Text("Saved on this phone. Clear the text to delete it.") },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun JumpDialog(count: Int, onDismiss: () -> Unit, onJump: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val number = text.toIntOrNull()?.takeIf { it in 1..count }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to Article") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { new -> text = new.filter(Char::isDigit).take(4) },
                label = { Text("1 – $count") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { number?.let(onJump) }),
            )
        },
        confirmButton = { TextButton(onClick = { number?.let(onJump) }, enabled = number != null) { Text("Go") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
