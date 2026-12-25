package com.code7.techupdates.ui.sidebar

import com.code7.techupdates.ui.Routes
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.library.LibraryTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SidebarSelectionTest {
    private fun select(route: String?) =
        sidebarSelection(
            route = route,
            feedTab = FeedTab.LATEST,
            feedTopicId = "AI",
            forYouTopicId = "Security",
            libraryTab = LibraryTab.READ,
        )

    @Test
    fun news_highlightsItsFeedAndItsTopic() {
        val selection = select(Routes.NEWS)
        assertEquals(Routes.NEWS, selection.route)
        assertEquals(FeedTab.LATEST, selection.feed)
        assertEquals("AI", selection.topicId)
        assertEquals("news", selection.topicTagPrefix)
        assertNull(selection.libraryTab)
    }

    @Test
    fun forYou_highlightsOnlyItsOwnTopic() {
        val selection = select(Routes.FOR_YOU)
        assertEquals("Security", selection.topicId)
        assertEquals("foryou", selection.topicTagPrefix)
        assertNull(selection.feed)
        assertNull(selection.libraryTab)
    }

    @Test
    fun library_highlightsItsList() {
        val selection = select(Routes.LIBRARY)
        assertEquals(LibraryTab.READ, selection.libraryTab)
        assertNull(selection.feed)
        assertNull(selection.topicId)
    }

    @Test
    fun settings_highlightsOnlyTheDestination() {
        assertEquals(SidebarSelection(route = Routes.SETTINGS), select(Routes.SETTINGS))
    }

    @Test
    fun topic_appliesToForYouWhenOpen_andOtherwiseToNews() {
        assertEquals(Routes.FOR_YOU, topicRoute(Routes.FOR_YOU))
        assertEquals(Routes.NEWS, topicRoute(Routes.NEWS))
        assertEquals(Routes.NEWS, topicRoute(Routes.LIBRARY))
        assertEquals(Routes.NEWS, topicRoute(Routes.SETTINGS))
        assertEquals(Routes.NEWS, topicRoute(null))
    }

    @Test
    fun mySites_highlightsNoTopic_andIsListedOnlyWhenThere() {
        val selection =
            sidebarSelection(Routes.NEWS, FeedTab.MY_SITES, "AI", "", LibraryTab.LATER, showMySites = true)
        assertEquals(FeedTab.MY_SITES, selection.feed)
        assertNull(selection.topicId)
        assertEquals(FeedTab.entries, FeedTab.visible(selection.showMySites))
        assertEquals(listOf(FeedTab.TOP, FeedTab.LATEST, FeedTab.WEEK), FeedTab.visible(false))
    }
}
