package com.code7.techupdates.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.foryou.ForYouBrowseViewModel
import com.code7.techupdates.ui.topics.EditTopicRoute
import com.code7.techupdates.ui.topics.TopicsRoute

/** In the saved state of the Topics entry: the screen it was opened over. */
private const val KEYFROM = "from"

/** From Settings, and from the "Edit" of the chips and the sidebar. */
internal fun NavHostController.openTopics() {
    val from = currentBackStackEntry?.destination?.route
    navigate(Routes.TOPICS) { launchSingleTop = true }
    if (from != Routes.TOPICS) currentBackStackEntry?.savedStateHandle?.set(KEYFROM, from)
}

/** The Topics screen and "Add / edit a topic". */
internal fun NavGraphBuilder.topicRoutes(navController: NavHostController) {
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
    ) {
        EditTopicDestination(navController)
    }
}

/**
 * A topic added on the way from News or For you is selected there, and that list is shown; after anything else the
 * user is back on Topics.
 */
@Composable
private fun EditTopicDestination(navController: NavHostController) {
    val from = remember { navController.previousBackStackEntry?.savedStateHandle?.get<String>(KEYFROM) }
    val news = remember { navController.newsEntryOrNull() }
    val list = from?.takeIf { news != null && (it == Routes.NEWS || it == Routes.FOR_YOU) }
    // The list's own view model, which it shares with the sidebar.
    val select: ((String) -> Unit)? =
        when {
            news == null -> {
                null
            }

            list == Routes.NEWS -> {
                viewModel<FeedViewModel>(news, factory = FeedViewModel.Factory)::selectWhenKnown
            }

            list == Routes.FOR_YOU -> {
                viewModel<ForYouBrowseViewModel>(news, factory = ForYouBrowseViewModel.Factory)::selectWhenKnown
            }

            else -> {
                null
            }
        }
    EditTopicRoute(
        onBack = { navController.navigateUpOrNews() },
        onDone = { addedId ->
            if (addedId != null && list != null && select != null) {
                select(addedId)
                navController.popBackStack(list, inclusive = false)
            } else {
                navController.navigateUpOrNews()
            }
        },
    )
}
