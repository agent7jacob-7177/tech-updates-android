package com.code7.techupdates.ui.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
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

    /** The row on a phone, where the last topics are out of sight at first. */
    private fun chipsOnAPhone(
        selected: MutableState<String>,
        topics: MutableState<List<FeedTopic>?> = mutableStateOf(this.topics.drop(1) + Robotics),
    ) {
        compose.setContent {
            Code7Theme {
                Box(Modifier.width(360.dp).testTag("phone")) {
                    TopicChips(
                        selected.value,
                        { selected.value = it },
                        topics = topics.value,
                        leading = { Text("Sites") },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertWhollyInSight(tag: String) {
        val chip = compose.onNodeWithTag(tag).getBoundsInRoot()
        assertTrue("$tag at $chip", chip.left >= 0.dp && chip.right <= 336.dp)
    }

    @Test
    fun aChosenTopicAtTheEnd_comesIntoSight_andAllBringsTheStartBack() {
        val selected = mutableStateOf("")
        chipsOnAPhone(selected)
        compose.onAllNodesWithTag("news-topic-${Robotics.id}").assertCountEquals(0)

        selected.value = Robotics.id
        compose.waitForIdle()
        assertWhollyInSight("news-topic-${Robotics.id}")

        selected.value = ""
        compose.waitForIdle()
        assertWhollyInSight("news-topic-all")
    }

    @Test
    fun aTopicChosenBefore_isInSightAtTheStart_onceTheTopicsAreRead() {
        val topics = mutableStateOf<List<FeedTopic>?>(null)
        chipsOnAPhone(mutableStateOf(Robotics.id), topics)

        topics.value = this.topics.drop(1) + Robotics
        compose.waitForIdle()
        assertWhollyInSight("news-topic-${Robotics.id}")
    }

    @Test
    fun aRowTheUserMoved_staysThere() {
        chipsOnAPhone(mutableStateOf(""))
        compose.onNodeWithTag("phone").performTouchInput { swipeLeft(startX = 300f, endX = 60f, durationMillis = 800) }
        compose.waitForIdle()

        compose.onNodeWithTag("news-topic-programming").assertIsDisplayed()
        compose.onAllNodesWithTag("news-topic-all").assertCountEquals(0)
    }

    @Test
    fun whileTheTopicsAreRead_onlyAllIsThere() {
        compose.setContent { Code7Theme { TopicChips("", {}, topics = null) } }

        compose.onNodeWithTag("news-topic-all").assertIsDisplayed()
        compose.onAllNodesWithTag("news-topic-ai").assertCountEquals(0)
        compose.onAllNodesWithTag("news-topics-edit").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w1280dp-h600dp")
    fun sidebar_bringsAnotherChosenTopicIntoSight_butNotTheFirstOne() {
        val selected = mutableStateOf("Startups")
        compose.setContent {
            Code7Theme {
                val selection = SidebarSelection("news", topicId = selected.value)
                AppSidebar(
                    TopLevelItems,
                    selection,
                    SidebarCounts(),
                    SidebarActions(),
                    topics =
                        topics.drop(1) + Robotics,
                )
            }
        }
        compose.onNodeWithTag("news-topic-startups").assertIsNotDisplayed()
        compose.onNodeWithTag("nav-news").assertIsDisplayed()

        selected.value = Robotics.id
        compose.waitForIdle()
        compose.onNodeWithTag("news-topic-${Robotics.id}").assertIsDisplayed()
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
