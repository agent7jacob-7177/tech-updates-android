package com.code7.techupdates.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_library
import com.code7.techupdates.resources.ic_news
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.RecordingTouchFeedback
import com.code7.techupdates.ui.sidebar.AppSidebar
import com.code7.techupdates.ui.sidebar.IconStrip
import com.code7.techupdates.ui.sidebar.SidebarActions
import com.code7.techupdates.ui.sidebar.SidebarCounts
import com.code7.techupdates.ui.sidebar.SidebarSelection
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavigationSoundsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val feedback = RecordingTouchFeedback()
    private val items =
        listOf(
            BottomBarItem("news", Res.string.nav_news, Res.drawable.ic_news),
            BottomBarItem("library", Res.string.nav_library, Res.drawable.ic_library),
        )

    private fun show(content: @Composable () -> Unit) =
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalTouchFeedback provides feedback, content = content)
            }
        }

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performClick()

    private fun assertHeard(vararg events: FeedbackEvent) {
        compose.waitForIdle()
        assertEquals(events.toList(), feedback.events)
    }

    private fun assertOnlyTheOtherDestinationSelects() {
        tap("nav-news")
        assertHeard()
        tap("nav-library")
        assertHeard(FeedbackEvent.SELECT)
    }

    @Test
    fun bottomBar() {
        show { AppBottomBar(items, selectedRoute = "news", onSelect = {}) }
        assertOnlyTheOtherDestinationSelects()
    }

    @Test
    fun iconStrip() {
        show { IconStrip(items, selectedRoute = "news", onSelect = {}) }
        assertOnlyTheOtherDestinationSelects()
    }

    @Test
    fun sidebar_destinationsFeedsListsAndTopics() {
        show {
            AppSidebar(
                items = items,
                selection = SidebarSelection(route = "news", feed = FeedTab.TOP, topicId = ""),
                counts = SidebarCounts(),
                actions = SidebarActions(),
            )
        }
        assertOnlyTheOtherDestinationSelects()
        feedback.events.clear()
        tap("news-tab-top")
        compose.onNodeWithTag("news-topic-all").performScrollTo().performClick()
        assertHeard()
        compose.onNodeWithTag("news-tab-latest").performScrollTo().performClick()
        compose.onNodeWithTag("library-tab-read").performScrollTo().performClick()
        compose.onNodeWithTag("news-topic-security").performScrollTo().performClick()
        assertHeard(FeedbackEvent.SELECT, FeedbackEvent.SELECT, FeedbackEvent.SELECT)
    }
}
