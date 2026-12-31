package com.code7.techupdates.uitest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.ui.Routes
import com.code7.techupdates.ui.TopLevelItems
import com.code7.techupdates.ui.common.WithWindowSizeClass
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedContent
import com.code7.techupdates.ui.feed.FeedScreen
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.feed.FeedUiState
import com.code7.techupdates.ui.feed.Robotics
import com.code7.techupdates.ui.sidebar.AppSidebar
import com.code7.techupdates.ui.sidebar.SidebarActions
import com.code7.techupdates.ui.sidebar.SidebarCounts
import com.code7.techupdates.ui.sidebar.SidebarSelection
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An own topic as a new one is listed: after the built-in ones. */
private val WithOwnTopic = FeedTopic.Defaults + Robotics

/** A made-up list of the own topic. */
private fun ownTopicFeed(): FeedUiState {
    val content = UiFixtures.feed.content as FeedContent.Stories
    val titles = listOf("A robot that folds towels", "Teaching a robot to sort screws")
    val cards =
        content.cards.take(titles.size).mapIndexed { i, card ->
            card.copy(story = card.story.copy(title = titles[i]), topic = Robotics)
        }
    return UiFixtures.feed.copy(topicId = Robotics.id, topics = WithOwnTopic, content = content.copy(cards = cards))
}

private val Options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))

/** News with an own topic chosen and the topic row scrolled to "Edit". */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OwnTopicScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun capture(dark: Boolean) {
        compose.setContent {
            Code7Theme(darkTheme = dark, dynamicColor = false) { FeedScreen(ownTopicFeed(), FeedActions()) }
        }
        // "All", the topics, then "Edit": the chip row is the first list that scrolls.
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(WithOwnTopic.size + 1)
        compose.waitForIdle()
        compose.onNodeWithTag("news-topics-edit").assertExists()
        val theme = if (dark) "dark" else "light"
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/feed_own_topic_$theme.png",
            roborazziOptions = Options,
        )
    }

    @Test fun light() = capture(dark = false)

    @Test fun dark() = capture(dark = true)
}

/** The sidebar of a landscape tablet with an own topic chosen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicsSidebarScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Composable
    private fun Shell() {
        val selection = SidebarSelection(Routes.NEWS, feed = FeedTab.TOP, topicId = Robotics.id)
        WithWindowSizeClass(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize()) {
                AppSidebar(
                    TopLevelItems,
                    selection,
                    SidebarCounts(later = 2, read = 14),
                    SidebarActions(),
                    // Moved to the front, where the window shows it.
                    topics = listOf(Robotics) + FeedTopic.Defaults,
                )
                Box(Modifier.weight(1f).fillMaxHeight()) { FeedScreen(ownTopicFeed(), FeedActions()) }
            }
        }
    }

    @Test
    fun sidebar() {
        compose.setContent { Code7Theme(dynamicColor = false) { Shell() } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/tablet_landscape_own_topic.png",
            roborazziOptions = Options,
        )
    }
}
