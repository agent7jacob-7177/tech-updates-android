package com.code7.techupdates.ui.feed

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.ui.TopLevelItems
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.sidebar.AppSidebar
import com.code7.techupdates.ui.sidebar.SidebarActions
import com.code7.techupdates.ui.sidebar.SidebarCounts
import com.code7.techupdates.ui.sidebar.SidebarSelection
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.UiFixtures
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Chips, sidebar rows and "Edit" for the user's topics. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = "w1280dp-h800dp")
class TopicsUiTest {
    @get:Rule val compose = createComposeRule()

    /** Own topic first, then the built-in ones without "AI". */
    private val topics =
        listOf(Robotics) + FeedTopic.Defaults.map { if (it.id == "AI") it.copy(visible = false) else it }

    private fun left(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot().left

    private fun top(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot().top

    @Test
    fun chips_areTheShownTopicsInOrder_thenEdit() {
        var edits = 0
        compose.setContent { Code7Theme { TopicChips("", {}, topics = topics, onEdit = { edits++ }) } }

        compose.onAllNodesWithTag("news-topic-ai").assertCountEquals(0)
        compose.onNodeWithText("Robotics").assertIsDisplayed()
        assertTrue(left("news-topic-all") < left("news-topic-own-00000000"))
        assertTrue(left("news-topic-own-00000000") < left("news-topic-ml"))
        assertTrue(left("news-topic-startups") < left("news-topics-edit"))
        compose.onNodeWithTag("news-topics-edit").performClick()
        assertEquals(1, edits)
    }

    @Test
    fun whileTheTopicsAreRead_onlyAllIsThere() {
        compose.setContent { Code7Theme { TopicChips("", {}, topics = null) } }

        compose.onNodeWithTag("news-topic-all").assertIsDisplayed()
        compose.onAllNodesWithTag("news-topic-ai").assertCountEquals(0)
        compose.onAllNodesWithTag("news-topics-edit").assertCountEquals(0)
    }

    @Test
    fun sidebar_listsTheShownTopicsInOrder_andHasEdit() {
        var edits = 0
        compose.setContent {
            Code7Theme {
                AppSidebar(
                    TopLevelItems,
                    SidebarSelection("news", topicId = ""),
                    SidebarCounts(),
                    SidebarActions(onEditTopics = { edits++ }),
                    topics = topics,
                )
            }
        }

        compose.onAllNodesWithTag("news-topic-ai").assertCountEquals(0)
        assertTrue(top("news-topic-all") < top("news-topic-own-00000000"))
        assertTrue(top("news-topic-own-00000000") < top("news-topic-ml"))
        compose.onNodeWithTag("sidebar-topics-edit").performClick()
        assertEquals(1, edits)
    }

    @Test
    fun emptyListWithMorePages_offersLoadMore_insteadOfSayingThereAreNoStories() {
        val content = (UiFixtures.feed.content as FeedContent.Stories).copy(cards = emptyList(), canLoadMore = true)
        compose.setContent {
            Code7Theme { FeedScreen(UiFixtures.feed.copy(content = content), FeedActions()) }
        }

        compose.onNodeWithText("Load more").assertIsDisplayed()
        compose.onAllNodesWithText("No stories", substring = true).assertCountEquals(0)
    }
}
