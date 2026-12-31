package com.code7.techupdates.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.navigation.NavGraphBuilder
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
import com.code7.techupdates.ui.common.WindowSizeClass
import com.code7.techupdates.ui.common.WithWindowSizeClass
import com.code7.techupdates.ui.components.AppBottomBar
import com.code7.techupdates.ui.components.BottomBarItem
import com.code7.techupdates.ui.discussion.closeOnEscape
import com.code7.techupdates.ui.reader.ReaderNavigation
import com.code7.techupdates.ui.reader.ReaderRoute
import com.code7.techupdates.ui.reader.ReadingOrders
import com.code7.techupdates.ui.settings.SettingsRoute
import com.code7.techupdates.ui.sources.AddSourceRoute
import com.code7.techupdates.ui.sources.SourcesRoute
import com.code7.techupdates.ui.topics.EditTopicScreen
import com.code7.techupdates.ui.topics.TopicsRoute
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

/** The four top-level destinations, in the order of the bottom bar and the sidebar. */
val TopLevelItems = TopLevel.entries.map { BottomBarItem(it.route, it.label, it.icon) }
private val TopLevelRoutes = TopLevelItems.map { it.route }

/**
 * App shell: navigation (News, For you, Library, Settings) plus full-screen reader and comments. The navigation is
 * the bottom bar, at [WindowSizeClass.Tall] the icon strip, or at [WindowSizeClass.Expanded] the sidebar beside the
 * content; the same content stays composed when the window changes between them, so the open screen, its
 * selections, its scroll position and the story each screen has picked for the discussion (the panel at Expanded,
 * the sheet at Tall) stay.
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
    val showNavigation = destination == null || TopLevel.entries.any { it.route == destination.route }
    val openRoute = destination?.hierarchy?.firstOrNull { it.route in TopLevelRoutes }?.route
    var enteringForYou by rememberSaveable { mutableStateOf(false) }
    // A story the reader marked read as it closed; the list it went back to shows the Undo snackbar.
    var readFromReader by remember { mutableStateOf<ReadReceipt?>(null) }
    val orders = remember { ReadingOrders() }
    // From the panel or the sheet: in the order of the list beside it.
    val openArticle = { id: String -> navController.openReader(id, orders.around(openRoute, id)) }
    val selectDestination = { route: String ->
        if (route == Routes.FOR_YOU && destination?.route != route) enteringForYou = true
        navController.navigateTopLevel(route)
    }
    WithWindowSizeClass(Modifier.fillMaxSize()) { sizeClass ->
        val expanded = sizeClass == WindowSizeClass.Expanded
        val tall = sizeClass == WindowSizeClass.Tall
        val showSidebar = expanded && showNavigation
        val showStrip = tall && showNavigation
        val panel =
            rememberShellPanel(
                navController,
                backStackEntry,
                openRoute,
                showPanel = showSidebar || showStrip,
                docked = showStrip,
            )
        // One tree for all layouts, with the content at the same place in it: turning the device between the
        // sidebar, the icon strip and the bottom bar must not rebuild the screens (that would lose their scroll
        // positions). The panel comes after the content, so that it does not move it either. The sheet of the Tall
        // layout is below the row, over its whole width; the list ends at its top edge.
        Column(Modifier.fillMaxSize().closeOnEscape(enabled = panel.pickedId != null, onClose = panel.close)) {
            ShellRow(
                navController = navController,
                backStackEntry = backStackEntry,
                layout = ShellLayout(showSidebar, showStrip, expanded, tall),
                panel = panel,
                openRoute = openRoute,
                selectDestination = selectDestination,
                onOpenArticle = openArticle,
                content = {
                    AppContent(
                        navController = navController,
                        showBottomBar = showNavigation && !expanded && !tall,
                        openRoute = openRoute,
                        onSelectDestination = selectDestination,
                        enteringForYou = enteringForYou,
                        onForYouEntered = { enteringForYou = false },
                        readFromReader = readFromReader,
                        onReadFromReader = { readFromReader = it },
                        panel = panel.bridge,
                        orders = orders,
                        deepLinkStoryId = deepLinkStoryId,
                        onDeepLinkHandled = onDeepLinkHandled,
                        startRoute = startRoute,
                    )
                },
            )
            if (tall) DiscussionSheetSlot(panel, openArticle)
        }
    }
}

@Composable
private fun AppContent(
    navController: NavHostController,
    showBottomBar: Boolean,
    openRoute: String?,
    onSelectDestination: (String) -> Unit,
    enteringForYou: Boolean,
    onForYouEntered: () -> Unit,
    readFromReader: ReadReceipt?,
    onReadFromReader: (ReadReceipt?) -> Unit,
    panel: PanelBridge,
    orders: ReadingOrders,
    deepLinkStoryId: String?,
    onDeepLinkHandled: () -> Unit,
    startRoute: String?,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                AppBottomBar(items = TopLevelItems, selectedRoute = openRoute, onSelect = onSelectDestination)
            }
        },
    ) { padding ->
        AppNavHost(
            navController = navController,
            enteringForYou = enteringForYou,
            onForYouEntered = onForYouEntered,
            readFromReader = readFromReader,
            onReadFromReader = onReadFromReader,
            panel = panel,
            orders = orders,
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

/**
 * The News entry is the start destination, which top-level navigation never pops, so it is on the back stack
 * whenever a top-level screen is open. The view models that the sidebar shares with a screen are scoped to it.
 */
internal fun NavHostController.newsEntryOrNull(): NavBackStackEntry? =
    runCatching { getBackStackEntry(Routes.NEWS) }.getOrNull()

@Composable
private fun AppNavHost(
    navController: NavHostController,
    enteringForYou: Boolean,
    onForYouEntered: () -> Unit,
    readFromReader: ReadReceipt?,
    onReadFromReader: (ReadReceipt?) -> Unit,
    panel: PanelBridge,
    orders: ReadingOrders,
    modifier: Modifier = Modifier,
) {
    val readShown = { onReadFromReader(null) }
    NavHost(
        navController = navController,
        startDestination = Routes.NEWS,
        modifier = modifier,
    ) {
        listRoutes(
            navController,
            ListShellState(enteringForYou, onForYouEntered, readFromReader, readShown, orders),
            panel,
        )
        composable(
            route = Routes.STORY,
            arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
        ) { entry ->
            val opened = checkNotNull(entry.arguments?.read { getStringOrNull(Routes.ARG_ID) }) { "story id missing" }
            ReaderRoute(
                storyId = opened,
                order = remember(entry) { entry.readingOrder },
                navigation =
                    ReaderNavigation(
                        onBack = { navController.navigateUpOrNews() },
                        onOpenComments = { navController.navigate(Routes.comments(it)) },
                        onClose = { receipt -> navController.closeReader(entry, receipt, onReadFromReader) },
                        onArticle = {
                            entry.savedStateHandle[Routes.KEY_SHOWN] = it
                            // The list below shows this row when the reader closes; without a swipe it stays as it is.
                            if (it != opened || orders.lastArticle != null) orders.lastArticle = it
                        },
                    ),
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
            SettingsRoute(
                onOpenSources = { navController.navigate(Routes.SOURCES) { launchSingleTop = true } },
                onOpenTopics = { navController.navigate(Routes.TOPICS) { launchSingleTop = true } },
            )
        }
        topicRoutes(navController)
        composable(Routes.SOURCES) {
            SourcesRoute(
                onBack = { navController.navigateUpOrNews() },
                onAddWebsite = { navController.navigate(Routes.ADD_SOURCE) { launchSingleTop = true } },
            )
        }
        composable(Routes.ADD_SOURCE) {
            AddSourceRoute(onBack = { navController.navigateUpOrNews() })
        }
    }
}

internal fun NavHostController.navigateTopLevel(route: String) =
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

/**
 * Opens the reader on [storyId] with its own copy of [order], the ids it swipes between (empty: just this story). The
 * copy is in the entry's saved state, so it outlives a rotation and the process and nothing that happens in the list
 * changes it.
 */
internal fun NavHostController.openReader(
    storyId: String,
    order: List<String>,
) {
    navigate(Routes.story(storyId))
    if (order.isNotEmpty()) currentBackStackEntry?.savedStateHandle?.set(Routes.KEY_ORDER, ArrayList(order))
}

/** The [openReader] order of this reader entry; empty for a reader that was opened without one. */
internal val NavBackStackEntry.readingOrder: List<String>
    get() = savedStateHandle.get<List<String>>(Routes.KEY_ORDER).orEmpty()

/** The article this reader entry shows: the one it was opened on, or the last one swiped to. */
private val NavBackStackEntry.shownArticle: String?
    get() = savedStateHandle[Routes.KEY_SHOWN] ?: arguments?.read { getStringOrNull(Routes.ARG_ID) }

/** The discussion's story header: back to the reader it came from, or a new reader for that story. */
internal fun NavHostController.openReaderFromComments(storyId: String) {
    val below = previousBackStackEntry
    if (below?.destination?.route == Routes.STORY && below.shownArticle == storyId) {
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

/** The Topics screen, and the place of "Add / edit a topic": only its title until that screen exists. */
private fun NavGraphBuilder.topicRoutes(navController: NavHostController) {
    val edit = { id: String? -> navController.navigate(Routes.editTopic(id)) { launchSingleTop = true } }
    composable(Routes.TOPICS) {
        TopicsRoute(
            onBack = { navController.navigateUpOrNews() },
            onAddTopic = { edit(null) },
            onEditTopic = { edit(it) },
        )
    }
    composable(
        route = Routes.EDIT_TOPIC,
        arguments =
            listOf(
                navArgument(Routes.ARG_ID) {
                    type = NavType.StringType
                    nullable = true
                },
            ),
    ) { entry ->
        EditTopicScreen(
            isNew = entry.arguments?.read { getStringOrNull(Routes.ARG_ID) } == null,
            onBack = { navController.navigateUpOrNews() },
        )
    }
}

/** Deep-linked screens may have nothing below them: fall back to News. */
private fun NavHostController.navigateUpOrNews() {
    if (previousBackStackEntry != null) {
        popBackStack()
    } else {
        navigate(Routes.NEWS) { popUpTo(graph.id) { inclusive = true } }
    }
}
