package com.code7.techupdates.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_for_you
import com.code7.techupdates.resources.ic_library
import com.code7.techupdates.resources.ic_news
import com.code7.techupdates.resources.ic_settings
import com.code7.techupdates.resources.nav_for_you
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.resources.nav_settings
import com.code7.techupdates.ui.comments.CommentsRoute
import com.code7.techupdates.ui.components.AppBottomBar
import com.code7.techupdates.ui.components.BottomBarItem
import com.code7.techupdates.ui.feed.FeedRoute
import com.code7.techupdates.ui.foryou.ForYouRoute
import com.code7.techupdates.ui.library.LibraryRoute
import com.code7.techupdates.ui.reader.ReaderRoute
import com.code7.techupdates.ui.settings.SettingsRoute
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

private enum class TopLevel(
    val route: String,
    val label: StringResource,
    val icon: DrawableResource,
) {
    NEWS(Routes.NEWS, Res.string.nav_news, Res.drawable.ic_news),
    FOR_YOU(Routes.FOR_YOU, Res.string.nav_for_you, Res.drawable.ic_for_you),
    LIBRARY(Routes.LIBRARY, Res.string.nav_library, Res.drawable.ic_library),
    SETTINGS(Routes.SETTINGS, Res.string.nav_settings, Res.drawable.ic_settings),
}

private val TopLevelItems = TopLevel.entries.map { BottomBarItem(it.route, it.label, it.icon) }
private val TopLevelRoutes = TopLevelItems.map { it.route }

/**
 * App shell: bottom navigation (News, For you, Library, Settings) plus full-screen reader and comments.
 * [deepLinkStoryId] is a story to open from a web reader link (parsed by `DeepLink`, since
 * Navigation's URI patterns can't match the `#story/<id>` fragment); [onDeepLinkHandled] clears it.
 * [startRoute] is a screen to open once at launch (a top-level route or `story/<id>`/`comments/<id>`);
 * the iOS app takes it from its `-screen` launch argument for screenshots and UI checks.
 */
@Composable
fun AppRoot(
    deepLinkStoryId: String? = null,
    onDeepLinkHandled: () -> Unit = {},
    startRoute: String? = null,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = destination == null || TopLevel.entries.any { it.route == destination.route }
    var enteringForYou by rememberSaveable { mutableStateOf(false) }
    // A story the reader marked read as it closed; the list it went back to shows the Undo snackbar.
    var readFromReader by remember { mutableStateOf<ReadReceipt?>(null) }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                AppBottomBar(
                    items = TopLevelItems,
                    selectedRoute = destination?.hierarchy?.firstOrNull { it.route in TopLevelRoutes }?.route,
                    onSelect = { route ->
                        if (route == Routes.FOR_YOU && destination?.route != route) enteringForYou = true
                        navController.navigateTopLevel(route)
                    },
                )
            }
        },
    ) { padding ->
        AppNavHost(
            navController = navController,
            enteringForYou = enteringForYou,
            onForYouEntered = { enteringForYou = false },
            readFromReader = readFromReader,
            onReadFromReader = { readFromReader = it },
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        )
        // After NavHost in the same (sub)composition, so the graph is set when this runs.
        LaunchedEffect(deepLinkStoryId) {
            if (deepLinkStoryId != null) {
                navController.navigate(Routes.story(deepLinkStoryId)) {
                    popUpTo(navController.graph.findStartDestination().id)
                }
                onDeepLinkHandled()
            }
        }
        LaunchedEffect(startRoute) {
            when {
                startRoute == null || startRoute == Routes.NEWS -> Unit
                startRoute in TopLevelRoutes -> navController.navigateTopLevel(startRoute)
                else -> navController.navigate(startRoute)
            }
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    enteringForYou: Boolean,
    onForYouEntered: () -> Unit,
    readFromReader: ReadReceipt?,
    onReadFromReader: (ReadReceipt?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val readShown = { onReadFromReader(null) }
    NavHost(
        navController = navController,
        startDestination = Routes.NEWS,
        modifier = modifier,
    ) {
        composable(Routes.NEWS) {
            FeedRoute(
                onOpenStory = { navController.navigate(Routes.story(it)) },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                readFromReader = readFromReader,
                onReadFromReaderShown = readShown,
            )
        }
        composable(Routes.FOR_YOU) {
            ForYouRoute(
                onOpenStory = { navController.navigate(Routes.story(it)) },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                tabEntered = enteringForYou,
                onTabEnteredHandled = onForYouEntered,
                readFromReader = readFromReader,
                onReadFromReaderShown = readShown,
            )
        }
        composable(Routes.LIBRARY) {
            LibraryRoute(
                onOpenStory = { navController.navigate(Routes.story(it)) },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                readFromReader = readFromReader,
                onReadFromReaderShown = readShown,
            )
        }
        composable(
            route = Routes.STORY,
            arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
        ) { entry ->
            ReaderRoute(
                onBack = { navController.navigateUpOrNews() },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                onClose = { receipt -> navController.closeReader(entry, receipt, onReadFromReader) },
            )
        }
        composable(
            route = Routes.COMMENTS,
            arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
        ) {
            CommentsRoute(
                onBack = { navController.navigateUpOrNews() },
                onOpenStory = { navController.openReaderFromComments(it) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsRoute()
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) =
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

/** The discussion's story header: back to the reader it came from, or a new reader for that story. */
internal fun NavHostController.openReaderFromComments(storyId: String) {
    val below = previousBackStackEntry
    if (below?.destination?.route == Routes.STORY &&
        below.arguments?.read { getStringOrNull(Routes.ARG_ID) } == storyId
    ) {
        popBackStack()
    } else {
        navigate(Routes.story(storyId))
    }
}

/**
 * The reader closes itself after "mark read and close" (#333). [receipt] goes to the list below for
 * its Undo snackbar; the discussion has no snackbar, so it is dropped there. Does nothing if the
 * reader is no longer on top (Back was pressed meanwhile).
 */
private fun NavHostController.closeReader(
    reader: NavBackStackEntry,
    receipt: ReadReceipt?,
    onReadFromReader: (ReadReceipt?) -> Unit,
) {
    if (currentBackStackEntry != reader) return
    val below = previousBackStackEntry?.destination?.route
    navigateUpOrNews()
    if (receipt != null && (below == null || below in TopLevelRoutes)) onReadFromReader(receipt)
}

/** Deep-linked screens may have nothing below them: fall back to News. */
private fun NavHostController.navigateUpOrNews() {
    if (previousBackStackEntry != null) {
        popBackStack()
    } else {
        navigate(Routes.NEWS) { popUpTo(graph.id) { inclusive = true } }
    }
}
