package com.code7.techupdates.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.foryou.ForYouBrowseViewModel
import com.code7.techupdates.ui.library.LibraryTab
import com.code7.techupdates.ui.library.LibraryViewModel
import com.code7.techupdates.ui.sidebar.AppSidebar
import com.code7.techupdates.ui.sidebar.IconStrip
import com.code7.techupdates.ui.sidebar.SidebarActions
import com.code7.techupdates.ui.sidebar.SidebarCounts
import com.code7.techupdates.ui.sidebar.SidebarWidth
import com.code7.techupdates.ui.sidebar.sidebarSelection
import com.code7.techupdates.ui.sidebar.topicRoute

/** Which of the shell's zones are there: the sidebar or the icon strip, the panel (Expanded) or the sheet (Tall). */
internal data class ShellLayout(
    val showSidebar: Boolean,
    val showStrip: Boolean,
    val expanded: Boolean,
    val tall: Boolean,
)

/** The row above the sheet: sidebar or strip, the content, and the panel. */
@Composable
internal fun ColumnScope.ShellRow(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry?,
    layout: ShellLayout,
    panel: ShellPanel,
    openRoute: String?,
    selectDestination: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .consumeSafeDrawing(WindowInsetsSides.Bottom, layout.showStrip && panel.pickedId != null),
    ) {
        if (layout.showSidebar) {
            SidebarHost(navController, backStackEntry, openRoute, selectDestination)
        } else if (layout.showStrip) {
            IconStrip(TopLevelItems, openRoute, selectDestination)
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .consumeSafeDrawing(WindowInsetsSides.Start, layout.showSidebar || layout.showStrip)
                .consumeSafeDrawing(WindowInsetsSides.End, layout.expanded && panel.shown),
        ) { content() }
        if (layout.expanded) DiscussionPanelSlot(panel) { navController.navigate(Routes.story(it)) }
    }
}

/** What [content]'s window insets on [side] are already used for by a neighbour (the sidebar, the panel). */
@Composable
internal fun Modifier.consumeSafeDrawing(
    side: WindowInsetsSides,
    consume: Boolean,
): Modifier = if (consume) consumeWindowInsets(WindowInsets.safeDrawing.only(side)) else this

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
                if (route == Routes.FOR_YOU) {
                    forYouModel.selectTopic(topicId)
                } else {
                    // "My sites" has no topics: the one picked applies to Top.
                    if (feed.tab == FeedTab.MY_SITES) feedModel.selectTab(FeedTab.TOP)
                    feedModel.selectTopic(topicId)
                }
                goTo(route)
            },
        )
    AppSidebar(
        items = TopLevelItems,
        selection =
            sidebarSelection(
                openRoute,
                feed.tab,
                feed.topicId,
                forYou.filter.topicId,
                library.tab,
                feed.showMySites,
            ),
        counts =
            SidebarCounts(
                later = library.laterCount.takeUnless { library.isLoading },
                read = library.readCount.takeUnless { library.isLoading },
            ),
        actions = actions,
    )
}
