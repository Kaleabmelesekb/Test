package et.hig.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import et.hig.app.AppViewModel
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
import et.hig.app.tts.Speaker
import et.hig.core.Article
import et.hig.core.ArticleRef
import et.hig.core.Citation
import et.hig.core.CrossReferences
import et.hig.core.HeadingKind
import et.hig.core.Highlight
import et.hig.core.Line
import et.hig.core.Reading
import et.hig.core.UserData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A whole Title on one scrolling page. */
@Composable
fun ReaderScreen(
    loaded: LoadedLaw,
    laws: List<LoadedLaw>,
    unitIndex: Int,
    startArticle: Int,
    actions: Actions,
    userData: UserData,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onUnit: (Int) -> Unit,
    onOpenArticle: (Int) -> Unit,
    onOpenTab: (ArticleRef) -> Unit,
) {
    val units = remember(loaded) { Reading.units(loaded.law) }
    val unit = units[unitIndex.coerceIn(0, units.lastIndex)]
    val lines = remember(unit) { Reading.lines(loaded.law, unit) }
    // Where each Article begins. The first one keeps the headings above it in view.
    val positions = remember(lines) {
        buildMap {
            lines.forEachIndexed { index, line ->
                if (line is Line.ArticleHead) put(line.article.number, index)
            }
        }
    }
    fun position(article: Int) = if (article == unit.articles.firstOrNull()) 0 else positions[article] ?: 0

    val list = rememberLazyListState(position(startArticle))
    val scope = rememberCoroutineScope()
    val current by remember(lines) {
        derivedStateOf {
            val top = list.firstVisibleItemIndex.coerceIn(0, lines.lastIndex)
            when (val line = lines[top]) {
                is Line.ArticleHead -> line.article.number
                is Line.Body -> line.article.number
                // A heading: the next Article below it.
                is Line.Head -> positions.entries.firstOrNull { it.value > top }?.key
                    ?: unit.articles.first()
            }
        }
    }

    fun ref(article: Int) = ArticleRef(loaded.info.id, article)

    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }

    val view = LocalView.current
    val keepScreenOn = actions.settings.keepScreenOn
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    // Counted as opened only after a moment, so scrolling past does not count.
    LaunchedEffect(current) {
        delay(1500)
        viewModel.visit(ref(current))
    }

    var noteFor by rememberSaveable { mutableStateOf<Int?>(null) }
    var preview by rememberSaveable { mutableStateOf<Int?>(null) }
    var selected by remember { mutableStateOf<Pair<Line.Body, TextRange>?>(null) }
    val focus = LocalFocusManager.current
    fun clearSelection() {
        selected = null
        focus.clearFocus()
    }

    // Find a word inside this page.
    var finding by rememberSaveable { mutableStateOf(false) }
    var find by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val matches = remember(lines, find) {
        if (find.length < 2) emptyList() else lines.indices.filter { i ->
            val text = when (val line = lines[i]) {
                is Line.ArticleHead -> line.article.heading
                is Line.Body -> line.text
                is Line.Head -> line.heading.name
            }
            text.contains(find, ignoreCase = true)
        }
    }
    fun show(match: Int) {
        if (matches.isEmpty()) return
        at = (match + matches.size) % matches.size
        scope.launch { list.scrollToItem(matches[at]) }
    }
    LaunchedEffect(matches) { if (finding) show(0) }
    val found = matches.getOrNull(at)?.takeIf { finding }
    val unitIndexNow = units.indexOf(unit)

    val mentionedBy = remember(loaded) { CrossReferences.mentionedBy(loaded.law) }
    var folderFor by rememberSaveable { mutableStateOf<Int?>(null) }
    var linkedFor by rememberSaveable { mutableStateOf<Int?>(null) }

    fun openHere(number: Int) {
        if (number in unit.articles) scope.launch { list.scrollToItem(position(number)) }
        else onOpenArticle(number)
    }

    var titleMenu by remember { mutableStateOf(false) }
    var articleSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            GreenBar(
                onBack = onBack,
                title = {
                    Box {
                        Row(
                            Modifier.clickable { titleMenu = true }.testTag("title-menu"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f, fill = false)) {
                                Text(
                                    unit.node.heading.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    unit.node.heading.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose Title")
                        }
                        DropdownMenu(expanded = titleMenu, onDismissRequest = { titleMenu = false }) {
                            units.forEachIndexed { index, other ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            if (other.node !== other.book) {
                                                Text(other.book.heading.label, style = MaterialTheme.typography.labelSmall)
                                            }
                                            Text("${other.node.heading.label} ${other.node.heading.name}")
                                        }
                                    },
                                    onClick = {
                                        titleMenu = false
                                        onUnit(index)
                                    },
                                )
                            }
                        }
                    }
                },
            ) {
                Row(
                    Modifier.clickable { articleSheet = true }.padding(8.dp).testTag("article-menu"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("$current", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose Article", tint = Color.White)
                }
                if (speaker.isSpeaking) {
                    IconButton(onClick = speaker::stop) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop reading")
                    }
                }
                IconButton(
                    onClick = {
                        finding = !finding
                        find = ""
                    },
                ) { Icon(Icons.Filled.Search, contentDescription = "Find on this page") }
                TextButtonAction(actions)
            }
        },
        bottomBar = {
            val selection = selected
            if (selection != null) {
                val (line, range) = selection
                val target = ref(line.article.number)
                val quote = line.text.substring(range.min, range.max)
                SelectionBar(
                    highlighted = userData.highlightsIn(target, line.text).any {
                        val marked = it.range(line.text)
                        marked.first < range.max && marked.last >= range.min
                    },
                    onHighlight = {
                        viewModel.highlight(target, line.text, it, range.min, range.max)
                        clearSelection()
                    },
                    onCopy = {
                        copyText(context, Citation.paragraphText(loaded.info, line.article, quote))
                        clearSelection()
                    },
                    onShare = {
                        shareText(
                            context,
                            Citation.of(loaded.info, line.article),
                            Citation.paragraphText(loaded.info, line.article, quote),
                        )
                        clearSelection()
                    },
                    onClose = ::clearSelection,
                )
            } else BottomAppBar {
                TextButton(onClick = { onUnit(unitIndexNow - 1) }, enabled = unitIndexNow > 0) { Text("‹ Previous") }
                Text(
                    "${unit.articles.indexOf(current) + 1} of ${unit.articles.size} Articles",
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onUnit(unitIndexNow + 1) }, enabled = unitIndexNow < units.lastIndex) {
                    Text("Next ›")
                }
            }
        },
    ) { padding ->
        val style = actions.settings.readingStyle()
        val bold = style.copy(fontWeight = FontWeight.Bold)
        Column(Modifier.fillMaxSize().padding(padding)) {
            LinearProgressIndicator(
                progress = { (unit.articles.indexOf(current) + 1f) / unit.articles.size },
                modifier = Modifier.fillMaxWidth(),
            )
            if (userData.tabs.isNotEmpty()) {
                TabStrip(
                    tabs = userData.tabs,
                    laws = laws,
                    current = ref(current),
                    onOpen = { if (it.lawId == loaded.info.id) openHere(it.article) else onOpenTab(it) },
                    onClose = viewModel::closeTab,
                )
            }
            if (finding) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = find,
                        onValueChange = { find = it },
                        placeholder = { Text("Find on this page") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (matches.isEmpty()) "0" else "${at.coerceAtMost(matches.lastIndex) + 1}/${matches.size}",
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    TextButton(onClick = { show(at - 1) }) { Text("▲") }
                    TextButton(onClick = { show(at + 1) }) { Text("▼") }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            ) {
                itemsIndexed(lines) { index, line ->
                    when (line) {
                        is Line.Head -> {
                            val top = line.heading.kind <= HeadingKind.CHAPTER
                            Text(
                                "${line.heading.label} ${line.heading.name}".trim(),
                                style = if (line.heading.kind >= HeadingKind.SECTION) style else bold,
                                color = if (line.heading.kind == HeadingKind.BOOK) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.primary,
                                textAlign = if (top) TextAlign.Center else TextAlign.Start,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            )
                        }

                        is Line.ArticleHead -> ArticleHeading(
                            studied = ref(line.article.number) in userData.studied,
                            linked = (CrossReferences.mentions(line.article, loaded.law.articles.size) +
                                mentionedBy[line.article.number].orEmpty()).distinct().size,
                            onStudied = { viewModel.toggleStudied(ref(line.article.number)) },
                            onOpenTab = { viewModel.openTab(ref(line.article.number)) },
                            onFolder = { folderFor = line.article.number },
                            onLinked = { linkedFor = line.article.number },
                            found = index == found,
                            article = line.article,
                            style = bold,
                            bookmarked = userData.isBookmarked(ref(line.article.number)),
                            note = userData.note(ref(line.article.number))?.text,
                            onBookmark = { viewModel.toggleBookmark(ref(line.article.number)) },
                            onNote = { noteFor = line.article.number },
                            onShare = {
                                shareText(
                                    context,
                                    Citation.of(loaded.info, line.article),
                                    Citation.shareText(loaded.info, line.article),
                                )
                            },
                            onCopy = { copyText(context, Citation.shareText(loaded.info, line.article)) },
                            onListen = {
                                if (!speaker.speak(listOf(line.article.heading) + line.article.paragraphs)) {
                                    Toast.makeText(context, "Read-aloud is not available", Toast.LENGTH_LONG).show()
                                }
                            },
                        )

                        is Line.Body -> Paragraph(
                            found = index == found,
                            line = line,
                            articleCount = loaded.law.articles.size,
                            highlights = userData.highlightsIn(ref(line.article.number), line.text),
                            active = selected?.first == line,
                            settings = actions.settings,
                            onReference = { preview = it },
                            onSelection = { range ->
                                if (range != null) selected = line to range
                                else if (selected?.first == line) selected = null
                            },
                        )
                    }
                }
            }
        }
    }

    noteFor?.let { number ->
        NoteDialog(
            initial = userData.note(ref(number))?.text.orEmpty(),
            onDismiss = { noteFor = null },
            onSave = {
                viewModel.setNote(ref(number), it)
                noteFor = null
            },
        )
    }

    preview?.let { loaded.law.article(it) }?.let { target ->
        ModalBottomSheet(onDismissRequest = { preview = null }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            ) {
                Text(target.heading, style = MaterialTheme.typography.titleLarge)
                target.paragraphs.forEach {
                    Text(it, style = actions.settings.bodyStyle(), modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                }
                Button(
                    onClick = {
                        preview = null
                        val index = units.indexOfFirst { target.number in it.articles }
                        if (index == units.indexOf(unit)) {
                            scope.launch { list.scrollToItem(position(target.number)) }
                        } else {
                            onOpenArticle(target.number)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                ) { Text("Open Article ${target.number}") }
            }
        }
    }

    folderFor?.let { number ->
        FolderDialog(
            folders = userData.folders,
            ref = ref(number),
            onToggle = { viewModel.toggleInFolder(it, ref(number)) },
            onCreate = { viewModel.createFolder(it, ref(number)) },
            onDismiss = { folderFor = null },
        )
    }

    linkedFor?.let { loaded.law.article(it) }?.let { article ->
        LinkedSheet(
            law = loaded,
            mentions = CrossReferences.mentions(article, loaded.law.articles.size),
            mentionedBy = mentionedBy[article.number].orEmpty(),
            onOpen = {
                linkedFor = null
                openHere(it)
            },
            onDismiss = { linkedFor = null },
        )
    }

    if (articleSheet) {
        ModalBottomSheet(onDismissRequest = { articleSheet = false }) {
            LazyColumn(Modifier.navigationBarsPadding()) {
                items(unit.articles) { number ->
                    Text(
                        loaded.law.article(number)!!.heading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                articleSheet = false
                                scope.launch { list.scrollToItem(position(number)) }
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

/** The heading uses the full width; tapping it opens the Article's actions. */
@Composable
private fun ArticleHeading(
    article: Article,
    style: TextStyle,
    found: Boolean,
    bookmarked: Boolean,
    note: String?,
    onBookmark: () -> Unit,
    onNote: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onListen: () -> Unit,
    studied: Boolean,
    linked: Int,
    onStudied: () -> Unit,
    onOpenTab: () -> Unit,
    onFolder: () -> Unit,
    onLinked: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var sourceNote by remember { mutableStateOf(false) }
    fun choose(action: () -> Unit): () -> Unit = {
        menu = false
        action()
    }
    Column(Modifier.padding(top = 14.dp, bottom = 2.dp)) {
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (found) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
                    .clickable(onClickLabel = "Article actions") { menu = true },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(article.heading, style = style, modifier = Modifier.weight(1f).testTag("article-${article.number}"))
                if (studied) {
                    Icon(Icons.Filled.CheckCircle, "Studied", tint = MaterialTheme.colorScheme.primary)
                }
                if (bookmarked) {
                    Icon(Icons.Filled.Bookmark, "Bookmarked", tint = MaterialTheme.colorScheme.primary)
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (bookmarked) "Remove bookmark" else "Bookmark") },
                    onClick = choose(onBookmark),
                )
                DropdownMenuItem(
                    text = { Text(if (studied) "Unmark as studied" else "Mark as studied") },
                    onClick = choose(onStudied),
                )
                DropdownMenuItem(text = { Text("Open in a tab") }, onClick = choose(onOpenTab))
                DropdownMenuItem(text = { Text("Add to folder") }, onClick = choose(onFolder))
                DropdownMenuItem(text = { Text("Share") }, onClick = choose(onShare))
                DropdownMenuItem(text = { Text("Copy") }, onClick = choose(onCopy))
                DropdownMenuItem(text = { Text("My note") }, onClick = choose(onNote))
                DropdownMenuItem(text = { Text("Read aloud") }, onClick = choose(onListen))
                if (article.notes.isNotEmpty()) {
                    DropdownMenuItem(text = { Text("About the source text") }, onClick = choose { sourceNote = true })
                }
            }
        }
        if (linked > 0) {
            Text(
                if (linked == 1) "1 linked Article ›" else "$linked linked Articles ›",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onLinked).padding(vertical = 4.dp),
            )
        }
        if (note != null) {
            Card(onClick = onNote, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text("My note: $note", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (sourceNote) {
        AlertDialog(
            onDismissRequest = { sourceNote = false },
            title = { Text("About the source text") },
            text = { Text(article.notes.joinToString("\n\n")) },
            confirmButton = { TextButton(onClick = { sourceNote = false }) { Text("Close") } },
        )
    }
}

/** One paragraph of law. Words are selected the usual Android way: press, hold and drag. */
@Composable
private fun Paragraph(
    line: Line.Body,
    articleCount: Int,
    highlights: List<Highlight>,
    active: Boolean,
    found: Boolean,
    settings: Settings,
    onReference: (Int) -> Unit,
    onSelection: (TextRange?) -> Unit,
) {
    val text = line.text
    val linkColor = MaterialTheme.colorScheme.primary
    val links = remember(text, settings.linkReferences) {
        if (!settings.linkReferences) emptyList()
        else CrossReferences.find(text, articleCount).filter { it.article != line.article.number }
    }
    val annotated = remember(text, links, linkColor, highlights) {
        buildAnnotatedString {
            append(text)
            highlights.forEach {
                val range = it.range(text)
                val swatch = HighlightColors[it.color.coerceIn(0, HighlightColors.lastIndex)]
                addStyle(SpanStyle(background = swatch.copy(alpha = 0.35f)), range.first, range.last + 1)
            }
            links.forEach {
                addStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    it.range.first,
                    it.range.last + 1,
                )
            }
        }
    }
    var field by remember(text) { mutableStateOf(TextFieldValue(text)) }
    LaunchedEffect(active) { if (!active) field = field.copy(selection = TextRange.Zero) }
    BasicTextField(
        value = field,
        onValueChange = { new ->
            val selection = new.selection
            if (selection.collapsed) {
                // A tap. Forget the cursor position, so the same spot can be tapped again.
                links.find { selection.start in it.range }?.let { onReference(it.article) }
                field = TextFieldValue(text)
                onSelection(null)
            } else {
                field = TextFieldValue(text, selection)
                onSelection(selection)
            }
        },
        readOnly = true,
        textStyle = settings.bodyStyle().copy(color = MaterialTheme.colorScheme.onSurface),
        visualTransformation = { TransformedText(annotated, OffsetMapping.Identity) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (line.level * 18).dp, top = 4.dp, bottom = 4.dp)
            .then(if (found) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier),
    )
}

/** Shown while words are selected. */
@Composable
private fun SelectionBar(
    highlighted: Boolean,
    onHighlight: (Int?) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().horizontalScroll(rememberScrollState()).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightColors.forEachIndexed { index, swatch ->
                Box(
                    Modifier
                        .size(36.dp)
                        .background(swatch, CircleShape)
                        .clickable { onHighlight(index) }
                        .semantics { contentDescription = "Highlight ${HighlightNames[index]}" },
                )
            }
            if (highlighted) TextButton(onClick = { onHighlight(null) }) { Text("Remove") }
            IconButton(onClick = onCopy) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy") }
            IconButton(onClick = onShare) { Icon(Icons.Filled.Share, contentDescription = "Share") }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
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
