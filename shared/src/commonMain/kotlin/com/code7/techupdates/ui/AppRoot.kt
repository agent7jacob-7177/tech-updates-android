package com.code7.techupdates.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.code7.techupdates.ui.common.WindowSizeClass
import com.code7.techupdates.ui.common.WithWindowSizeClass
import com.code7.techupdates.ui.components.AppBottomBar
import com.code7.techupdates.ui.components.BottomBarItem
import com.code7.techupdates.ui.feed.FeedRoute
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.foryou.ForYouBrowseViewModel
import com.code7.techupdates.ui.foryou.ForYouRoute
import com.code7.techupdates.ui.library.LibraryRoute
import com.code7.techupdates.ui.library.LibraryTab
import com.code7.techupdates.ui.library.LibraryViewModel
import com.code7.techupdates.ui.reader.ReaderRoute
import com.code7.techupdates.ui.settings.SettingsRoute
import com.code7.techupdates.ui.sidebar.AppSidebar
import com.code7.techupdates.ui.sidebar.SidebarActions
import com.code7.techupdates.ui.sidebar.SidebarCounts
import com.code7.techupdates.ui.sidebar.SidebarWidth
import com.code7.techupdates.ui.sidebar.sidebarSelection
import com.code7.techupdates.ui.sidebar.topicRoute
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
 * the bottom bar, or at [WindowSizeClass.Expanded] the sidebar beside the content; the same content stays composed
 * when the window changes between the two, so the open screen, its selections and its scroll position stay.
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
    val selectDestination = { route: String ->
        if (route == Routes.FOR_YOU && destination?.route != route) enteringForYou = true
        navController.navigateTopLevel(route)
    }
    WithWindowSizeClass(Modifier.fillMaxSize()) { sizeClass ->
        val expanded = sizeClass == WindowSizeClass.Expanded
        val showSidebar = expanded && showNavigation
        // One tree for both layouts, with the content at the same place in it: turning the device between the
        // sidebar and the bottom bar must not rebuild the screens (that would lose their scroll positions).
        Row(Modifier.fillMaxSize()) {
            if (showSidebar) {
                SidebarHost(navController, backStackEntry, openRoute, selectDestination)
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (showSidebar) {
                            Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                        } else {
                            Modifier
                        },
                    ),
            ) {
                AppContent(
                    navController = navController,
                    showBottomBar = showNavigation && !expanded,
                    openRoute = openRoute,
                    onSelectDestination = selectDestination,
                    enteringForYou = enteringForYou,
                    onForYouEntered = { enteringForYou = false },
                    readFromReader = readFromReader,
                    onReadFromReader = { readFromReader = it },
                    deepLinkStoryId = deepLinkStoryId,
                    onDeepLinkHandled = onDeepLinkHandled,
                    startRoute = startRoute,
                )
            }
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
 * The sidebar with the selections it shows and changes: the ones of the feed, For you and the library, which live in
 * their view models (scoped to the News entry, see [newsEntry]); there is no second copy of them here.
 */
@Composable
private fun SidebarHost(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry?,
    openRoute: String?,
    onSelectDestination: (String) -> Unit,
) {
    val newsEntry = remember(backStackEntry) { backStackEntry?.let { navController.newsEntryOrNull() } }
    if (newsEntry == null) {
        // The graph is not set yet: keep the room so that the content does not jump.
        Spacer(Modifier.width(SidebarWidth).fillMaxHeight())
        return
    }
    val feedModel = viewModel<FeedViewModel>(newsEntry, factory = FeedViewModel.Factory)
    val forYouModel = viewModel<ForYouBrowseViewModel>(newsEntry, factory = ForYouBrowseViewModel.Factory)
    val libraryModel = viewModel<LibraryViewModel>(newsEntry, factory = LibraryViewModel.Factory)
    val feed by feedModel.uiState.collectAsStateWithLifecycle()
    val forYou by forYouModel.uiState.collectAsStateWithLifecycle()
    val library by libraryModel.uiState.collectAsStateWithLifecycle()
    val goTo = { route: String -> if (openRoute != route) navController.navigateTopLevel(route) }
    val actions =
        SidebarActions(
            onSelectDestination = onSelectDestination,
            onSelectFeed = { tab: FeedTab ->
                feedModel.selectTab(tab)
                goTo(Routes.NEWS)
            },
            onSelectLibraryTab = { tab: LibraryTab ->
                libraryModel.selectTab(tab)
                goTo(Routes.LIBRARY)
            },
            onSelectTopic = { topicId ->
                val route = topicRoute(openRoute)
                if (route == Routes.FOR_YOU) forYouModel.selectTopic(topicId) else feedModel.selectTopic(topicId)
                goTo(route)
            },
        )
    AppSidebar(
        items = TopLevelItems,
        selection = sidebarSelection(openRoute, feed.tab, feed.topicId, forYou.filter.topicId, library.tab),
        counts =
            SidebarCounts(
                later = library.laterCount.takeUnless { library.isLoading },
                read = library.readCount.takeUnless { library.isLoading },
            ),
        actions = actions,
    )
}

/**
 * The News entry is the start destination, which top-level navigation never pops, so it is on the back stack
 * whenever a top-level screen is open. The view models that the sidebar shares with a screen are scoped to it.
 */
private fun NavHostController.newsEntryOrNull(): NavBackStackEntry? =
    runCatching { getBackStackEntry(Routes.NEWS) }.getOrNull()

/** The view model that a screen shares with the sidebar: scoped to the News entry rather than to the screen's own. */
@Composable
private inline fun <reified VM : ViewModel> sharedViewModel(
    navController: NavHostController,
    entry: NavBackStackEntry,
    factory: ViewModelProvider.Factory,
): VM {
    val owner = remember(entry) { navController.newsEntryOrNull() ?: entry }
    return viewModel(owner, factory = factory)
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
        composable(Routes.FOR_YOU) { entry ->
            ForYouRoute(
                browseViewModel = sharedViewModel(navController, entry, ForYouBrowseViewModel.Factory),
                onOpenStory = { navController.navigate(Routes.story(it)) },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                tabEntered = enteringForYou,
                onTabEnteredHandled = onForYouEntered,
                readFromReader = readFromReader,
                onReadFromReaderShown = readShown,
            )
        }
        composable(Routes.LIBRARY) { entry ->
            LibraryRoute(
                viewModel = sharedViewModel(navController, entry, LibraryViewModel.Factory),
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
