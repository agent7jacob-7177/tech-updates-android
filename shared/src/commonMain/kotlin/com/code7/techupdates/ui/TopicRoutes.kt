package com.code7.techupdates.ui

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.code7.techupdates.ui.topics.EditTopicScreen
import com.code7.techupdates.ui.topics.TopicsRoute

/** From Settings, and from the "Edit" of the chips and the sidebar. */
internal fun NavHostController.openTopics() = navigate(Routes.TOPICS) { launchSingleTop = true }

/** The Topics screen, and the place of "Add / edit a topic": only its title until that screen exists. */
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
    ) { entry ->
        EditTopicScreen(
            isNew = entry.arguments?.read { getStringOrNull(Routes.ARG_ID) } == null,
            onBack = { navController.navigateUpOrNews() },
        )
    }
}
