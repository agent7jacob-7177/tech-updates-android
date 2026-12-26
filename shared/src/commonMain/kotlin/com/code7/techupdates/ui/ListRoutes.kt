package com.code7.techupdates.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.ui.feed.FeedRoute
import com.code7.techupdates.ui.foryou.ForYouBrowseViewModel
import com.code7.techupdates.ui.foryou.ForYouRoute
import com.code7.techupdates.ui.library.LibraryRoute
import com.code7.techupdates.ui.library.LibraryViewModel

/**
 * News, For you and Library. With the discussion panel ([panel]) a story is picked there instead of opening a screen.
 * [ListShellState.readShown] tells the shell that the Undo of a story the reader marked read has been shown.
 */
internal fun NavGraphBuilder.listRoutes(
    navController: NavHostController,
    shell: ListShellState,
    panel: PanelBridge,
) {
    composable(Routes.NEWS) {
        val handle = panel.handleFor(Routes.NEWS)
        WithPickedStory(handle) {
            FeedRoute(
                onOpenStory = { navController.navigate(Routes.story(it)) },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                readFromReader = shell.readFromReader,
                onReadFromReaderShown = shell.readShown,
                panel = handle,
                onOpenSources = { navController.navigate(Routes.SOURCES) { launchSingleTop = true } },
            )
        }
    }
    composable(Routes.FOR_YOU) { entry ->
        val handle = panel.handleFor(Routes.FOR_YOU)
        WithPickedStory(handle) {
            ForYouRoute(
                browseViewModel = sharedViewModel(navController, entry, ForYouBrowseViewModel.Factory),
                onOpenStory = { navController.navigate(Routes.story(it)) },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                tabEntered = shell.enteringForYou,
                onTabEnteredHandled = shell.onForYouEntered,
                readFromReader = shell.readFromReader,
                onReadFromReaderShown = shell.readShown,
                panel = handle,
            )
        }
    }
    composable(Routes.LIBRARY) { entry ->
        val handle = panel.handleFor(Routes.LIBRARY)
        WithPickedStory(handle) {
            LibraryRoute(
                viewModel = sharedViewModel(navController, entry, LibraryViewModel.Factory),
                onOpenStory = { navController.navigate(Routes.story(it)) },
                onOpenComments = { navController.navigate(Routes.comments(it)) },
                readFromReader = shell.readFromReader,
                onReadFromReaderShown = shell.readShown,
                panel = handle,
            )
        }
    }
}

/** The view model that a screen shares with the sidebar: scoped to the News entry rather than to the screen's own. */
@Composable
internal inline fun <reified VM : ViewModel> sharedViewModel(
    navController: NavHostController,
    entry: NavBackStackEntry,
    factory: ViewModelProvider.Factory,
): VM {
    val owner = remember(entry) { navController.newsEntryOrNull() ?: entry }
    return viewModel(owner, factory = factory)
}
