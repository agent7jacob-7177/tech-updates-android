package com.code7.techupdates.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.common.LocalWindowSizeClass
import com.code7.techupdates.ui.common.WindowSizeClass
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedScreen
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.foryou.ForYouActions
import com.code7.techupdates.ui.foryou.ForYouBrowse
import com.code7.techupdates.ui.foryou.ForYouScreen
import com.code7.techupdates.ui.library.LibraryActions
import com.code7.techupdates.ui.library.LibraryScreen
import com.code7.techupdates.ui.library.LibraryUiState
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiFixtures
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the screens leave out when the sidebar has the controls (Expanded), and that they keep it below. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExpandedContentTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun render(
        sizeClass: WindowSizeClass,
        width: Dp = 1280.dp,
        content: @Composable () -> Unit,
    ) {
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalWindowSizeClass provides sizeClass) {
                    Box(Modifier.size(width, 800.dp)) { content() }
                }
            }
        }
        compose.waitForIdle()
    }

    private val feed = @Composable { FeedScreen(UiFixtures.feed, FeedActions()) }
    private val forYou =
        @Composable {
            ForYouScreen(
                UiFixtures.forYouRanked,
                ForYouBrowse(),
                ForYouActions(),
                FeedActions(),
                UiFixtures.FOR_YOU_NOW,
            )
        }
    private val library =
        @Composable {
            LibraryScreen(
                LibraryUiState(
                    laterCount = 2,
                    isLoading = false,
                    cards = PreviewData.cards,
                    nowEpochSec = PreviewData.NOW,
                ),
                LibraryActions(),
            )
        }

    @Test
    fun news_expanded_hasHeaderWithFeedNameAndCount_andNoWordmarkFeedControlOrChips() {
        render(WindowSizeClass.Expanded, content = feed)
        compose.onNodeWithText("Top").assertIsDisplayed()
        compose.onNodeWithTag("feed-header-count").assertTextContains("stories", substring = true)
        compose.onNodeWithTag("news-search").assertIsDisplayed()
        compose.onAllNodes(hasText("code7", substring = true)).assertCountEquals(0)
        compose.onAllNodesWithTag("news-tab-top").assertCountEquals(0)
        compose.onAllNodesWithTag("news-topic-ai").assertCountEquals(0)
        compose.onNodeWithText("Anthropic releases a new Claude model with longer context").assertIsDisplayed()
    }

    @Test
    fun news_belowExpanded_isAsOnAPhone() {
        render(WindowSizeClass.Medium, width = 834.dp, content = feed)
        compose.onNodeWithText("code7/updates").assertIsDisplayed()
        compose.onNodeWithTag("news-tab-top").assertIsDisplayed()
        compose.onNodeWithTag("news-topic-ai").assertIsDisplayed()
        compose.onAllNodesWithTag("feed-header-count").assertCountEquals(0)
    }

    @Test
    fun forYou_expanded_hasNoChips_andNoWordmark() {
        render(WindowSizeClass.Expanded, content = forYou)
        compose.onAllNodesWithTag("foryou-topic-ai").assertCountEquals(0)
        compose.onAllNodes(hasText("code7", substring = true)).assertCountEquals(0)
        compose.onNodeWithTag("foryou-search").assertIsDisplayed()
    }

    @Test
    fun forYou_belowExpanded_keepsChips() {
        render(WindowSizeClass.Medium, width = 834.dp, content = forYou)
        compose.onNodeWithTag("foryou-topic-ai").assertIsDisplayed()
    }

    @Test
    fun library_expanded_hasNoSegmentedTabs() {
        render(WindowSizeClass.Expanded, content = library)
        compose.onAllNodesWithTag("library-tab-later").assertCountEquals(0)
        compose.onAllNodesWithTag("library-tab-read").assertCountEquals(0)
    }

    @Test
    fun library_belowExpanded_keepsTabs() {
        render(WindowSizeClass.Medium, width = 834.dp, content = library)
        compose.onNodeWithTag("library-tab-later").assertIsDisplayed()
        compose.onNodeWithTag("library-tab-read").assertIsDisplayed()
    }
}
