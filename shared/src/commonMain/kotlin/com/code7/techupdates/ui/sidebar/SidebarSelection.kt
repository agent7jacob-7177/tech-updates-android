package com.code7.techupdates.ui.sidebar

import com.code7.techupdates.ui.Routes
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.library.LibraryTab

/**
 * What the sidebar highlights. Only what applies to the open screen is set: the feed and topic of News, the topic
 * of For you, the list of Library; Settings has none of them.
 */
data class SidebarSelection(
    /** The open top-level destination, null in a full-screen one. */
    val route: String? = null,
    val feed: FeedTab? = null,
    val libraryTab: LibraryTab? = null,
    val topicId: String? = null,
    /** Test tag prefix of the topic rows: the ones of the chips on the screen the topic applies to. */
    val topicTagPrefix: String = NEWS_PREFIX,
    /** Whether the feeds include "My sites". */
    val showMySites: Boolean = false,
) {
    companion object {
        const val NEWS_PREFIX = "news"
        const val FOR_YOU_PREFIX = "foryou"
    }
}

/** The highlights for the open screen [route], from the feed's, For you's and the library's own selections. */
fun sidebarSelection(
    route: String?,
    feedTab: FeedTab,
    feedTopicId: String,
    forYouTopicId: String,
    libraryTab: LibraryTab,
    showMySites: Boolean = false,
): SidebarSelection =
    when (route) {
        Routes.NEWS -> {
            // "My sites" has no topics.
            SidebarSelection(route, feed = feedTab, topicId = feedTopicId.takeUnless { feedTab == FeedTab.MY_SITES })
        }

        Routes.FOR_YOU -> {
            SidebarSelection(route, topicId = forYouTopicId, topicTagPrefix = SidebarSelection.FOR_YOU_PREFIX)
        }

        Routes.LIBRARY -> {
            SidebarSelection(route, libraryTab = libraryTab)
        }

        else -> {
            SidebarSelection(route)
        }
    }.copy(showMySites = showMySites)

/** The screen a topic chosen in the sidebar applies to: For you when that is open, otherwise News. */
fun topicRoute(openRoute: String?): String = if (openRoute == Routes.FOR_YOU) Routes.FOR_YOU else Routes.NEWS
