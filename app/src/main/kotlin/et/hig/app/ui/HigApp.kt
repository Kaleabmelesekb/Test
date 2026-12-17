package et.hig.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import et.hig.app.AppViewModel
import et.hig.app.Library
import et.hig.app.data.LoadedLaw
import et.hig.app.data.byId

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val SAVED = "saved"
    const val STUDY = "study"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val CONTENTS = "contents/{law}"
    const val READER = "reader/{law}/{article}"
    const val PREAMBLE = "preamble/{law}"
    const val NOTES = "notes/{law}"
    const val SOURCE = "source/{law}/{page}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Library", Icons.Filled.Home),
    Tab(Routes.SEARCH, "Search", Icons.Filled.Search),
    Tab(Routes.SAVED, "Saved", Icons.Filled.Bookmarks),
    Tab(Routes.STUDY, "Study", Icons.Filled.School),
    Tab(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

@Composable
fun HigApp(viewModel: AppViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    HigTheme(settings) {
        Surface(Modifier.fillMaxSize()) {
            when (val state = library) {
                Library.Loading -> Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is Library.Failed -> Box(Modifier.padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("The law data could not be loaded.\n\n${state.message}")
                }
                is Library.Ready -> Navigation(viewModel, state.laws)
            }
        }
    }
}

@Composable
private fun Navigation(viewModel: AppViewModel, laws: List<LoadedLaw>) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val userData by viewModel.userData.collectAsStateWithLifecycle()

    val openArticle: (String, Int) -> Unit = { law, number -> nav.navigate("reader/$law/$number") }
    val openContents: (String) -> Unit = { nav.navigate("contents/$it") }
    val openAbout: () -> Unit = { nav.navigate(Routes.ABOUT) }
    val back: () -> Unit = { nav.popBackStack() }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("tab-${tab.route}"),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            val lawArgument = listOf(navArgument("law") { type = NavType.StringType })

            composable(Routes.HOME) { HomeScreen(laws, userData, openContents, openArticle, openAbout) }
            composable(Routes.SEARCH) { SearchScreen(laws, openArticle) }
            composable(Routes.SAVED) { SavedScreen(laws, userData, viewModel::clearHistory, openArticle) }
            composable(Routes.STUDY) { StudyScreen(laws.first(), settings, openArticle) }
            composable(Routes.SETTINGS) { SettingsScreen(laws.first(), settings, viewModel, openAbout) }
            composable(Routes.ABOUT) {
                AboutScreen(
                    laws = laws,
                    onBack = back,
                    onOpenNotes = { nav.navigate("notes/$it") },
                    onOpenSource = { nav.navigate("source/$it/cover") },
                )
            }
            composable(Routes.CONTENTS, arguments = lawArgument) { entry ->
                val law = laws.byId(entry.arguments?.getString("law"))
                ContentsScreen(
                    loaded = law,
                    userData = userData,
                    onBack = back,
                    onOpenPreamble = { nav.navigate("preamble/${law.info.id}") },
                    onOpenArticle = { openArticle(law.info.id, it) },
                )
            }
            composable(
                Routes.READER,
                arguments = lawArgument + navArgument("article") { type = NavType.IntType },
            ) { entry ->
                val law = laws.byId(entry.arguments?.getString("law"))
                ReaderScreen(
                    loaded = law,
                    start = entry.arguments?.getInt("article") ?: 1,
                    settings = settings,
                    userData = userData,
                    viewModel = viewModel,
                    onBack = back,
                    onOpenArticle = { openArticle(law.info.id, it) },
                    onOpenContents = { openContents(law.info.id) },
                    onOpenSource = { nav.navigate("source/${law.info.id}/$it") },
                )
            }
            composable(Routes.PREAMBLE, arguments = lawArgument) { entry ->
                PreambleScreen(laws.byId(entry.arguments?.getString("law")), settings, back)
            }
            composable(Routes.NOTES, arguments = lawArgument) { entry ->
                val law = laws.byId(entry.arguments?.getString("law"))
                SourceNotesScreen(law, back) { openArticle(law.info.id, it) }
            }
            composable(
                Routes.SOURCE,
                arguments = lawArgument + navArgument("page") { type = NavType.StringType },
            ) { entry ->
                SourceScreen(
                    loaded = laws.byId(entry.arguments?.getString("law")),
                    startPage = entry.arguments?.getString("page") ?: "cover",
                    viewModel = viewModel,
                    onBack = back,
                )
            }
        }
    }
}
