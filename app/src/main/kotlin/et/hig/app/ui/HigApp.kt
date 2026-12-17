package et.hig.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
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
import et.hig.core.Reading

private const val READER = "reader/{law}/{unit}/{article}"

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
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val userData by viewModel.userData.collectAsStateWithLifecycle()
    val back: () -> Unit = { nav.popBackStack() }
    val openArticle: (String, Int) -> Unit = { lawId, number ->
        val unit = Reading.units(laws.byId(lawId).law).indexOfFirst { number in it.articles }
        nav.navigate("reader/$lawId/$unit/$number")
    }
    val actions = Actions(
        search = { nav.openTab("search") },
        saved = { nav.openTab("saved") },
        about = { nav.navigate("about") },
        settings = settings,
        update = viewModel::update,
    )
    val lawArgument = listOf(navArgument("law") { type = NavType.StringType })

    val route = nav.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.openTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
    NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
        composable("home") {
            HomeScreen(laws, userData, actions, { nav.navigate("titles/$it") }, openArticle, viewModel::closeTab)
        }
        composable("titles/{law}", arguments = lawArgument) { entry ->
            val law = laws.byId(entry.arguments?.getString("law"))
            TitlesScreen(
                loaded = law,
                studied = userData.studied,
                actions = actions,
                onBack = back,
                onPreamble = { nav.navigate("preamble/${law.info.id}") },
                onUnit = { nav.navigate("reader/${law.info.id}/$it/0") },
            )
        }
        composable("preamble/{law}", arguments = lawArgument) { entry ->
            PreambleScreen(laws.byId(entry.arguments?.getString("law")), actions, back)
        }
        composable(
            READER,
            arguments = lawArgument +
                navArgument("unit") { type = NavType.IntType } +
                navArgument("article") { type = NavType.IntType },
        ) { entry ->
            val law = laws.byId(entry.arguments?.getString("law"))
            ReaderScreen(
                loaded = law,
                laws = laws,
                unitIndex = entry.arguments?.getInt("unit") ?: 0,
                startArticle = entry.arguments?.getInt("article") ?: 0,
                actions = actions,
                userData = userData,
                viewModel = viewModel,
                onBack = back,
                onUnit = {
                    nav.navigate("reader/${law.info.id}/$it/0") { popUpTo(READER) { inclusive = true } }
                },
                onOpenArticle = { openArticle(law.info.id, it) },
                onOpenTab = {
                    val unit = Reading.units(laws.byId(it.lawId).law).indexOfFirst { u -> it.article in u.articles }
                    nav.navigate("reader/${it.lawId}/$unit/${it.article}") { popUpTo(READER) { inclusive = true } }
                },
            )
        }
        composable("search") { SearchScreen(laws, openArticle) }
        composable("settings") { SettingsScreen(actions) }
        composable("saved") {
            SavedScreen(laws, userData, viewModel::clearHistory, viewModel::deleteFolder, openArticle)
        }
        composable("about") { AboutScreen(back) }
    }
    }
}

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("search", "Search", Icons.Filled.Search),
    Tab("saved", "Saved", Icons.Filled.Bookmarks),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

private fun NavController.openTab(route: String) = navigate(route) {
    popUpTo("home") { saveState = true }
    launchSingleTop = true
    restoreState = true
}
