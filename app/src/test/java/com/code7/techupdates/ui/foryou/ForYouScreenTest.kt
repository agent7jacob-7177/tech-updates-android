package com.code7.techupdates.ui.foryou

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_read_later
import com.code7.techupdates.resources.feed_saved_later
import com.code7.techupdates.resources.feed_search_close
import com.code7.techupdates.resources.feed_search_open
import com.code7.techupdates.resources.feed_undo
import com.code7.techupdates.resources.story_menu_hide_detail
import com.code7.techupdates.resources.swipe_mark_read
import com.code7.techupdates.resources.swipe_marked_read
import com.code7.techupdates.resources.swipe_read_later
import com.code7.techupdates.resources.topic_programming
import com.code7.techupdates.ui.feed.FakeLibrary
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitNoText
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.performCustomAction
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ForYouScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val library = FakeLibrary()
    private val learner = FakeLearnerData()
    private val openedStories = mutableListOf<String>()
    private val openedComments = mutableListOf<String>()

    private val hidden = FakeHiddenSites()

    private fun launch() {
        val stories = listOf(story("1", RUST), story("2", BROWSER))
        val picks =
            ForYouViewModel(
                source = FakeCandidates(stories),
                library = library,
                learner = learner,
                computeDispatcher = Dispatchers.Main,
                hiddenSites = hidden,
            )
        val browse = ForYouBrowseViewModel(library, learner, hiddenSites = hidden)
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                ForYouRoute(
                    onOpenStory = { openedStories += it },
                    onOpenComments = { openedComments += it },
                    viewModel = picks,
                    browseViewModel = browse,
                )
            }
        }
        compose.awaitText(RUST)
    }

    /** Lets the search debounce pass, which runs on the main looper's clock. */
    private fun passDebounce() =
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FeedViewModel.SEARCH_DEBOUNCE_MS))

    @Test
    fun search_filtersThePicks_andClosingRestoresThem() {
        launch()
        compose.onNodeWithContentDescription(string(Res.string.feed_search_open)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput(" browser ")
        passDebounce()
        compose.awaitNoText(RUST)
        compose.awaitText(BROWSER)

        compose.onNodeWithContentDescription(string(Res.string.feed_search_close)).performClick()
        passDebounce()
        compose.awaitText(RUST)
        compose.onNodeWithText("code7/updates").assertIsDisplayed()
    }

    @Test
    fun topicChip_filtersThePicks() {
        launch()
        val chip = compose.onNode(hasText(string(Res.string.topic_programming)) and hasClickAction() and isSelectable())
        chip.performScrollTo().performClick()
        compose.awaitNoText(BROWSER)
        chip.assertIsSelected()
        compose.awaitText(RUST)
    }

    @Test
    fun card_opensStoryAndComments_andLearnsFromTheOpen() {
        launch()
        compose.onNodeWithText(RUST).performClick()
        assertEquals(listOf("1"), openedStories)
        compose.awaitCondition { learner.eventList.value.size == 1 }

        compose.onAllNodes(hasText("3") and hasClickAction()).onFirst().performClick()
        assertEquals(1, openedComments.size)
    }

    @Test
    fun bookmark_savesWithUndo() {
        launch()
        compose.onAllNodesWithContentDescription(string(Res.string.card_read_later)).onFirst().performClick()
        compose.awaitText(string(Res.string.feed_saved_later))
        assertEquals(1, library.later.value.size)
        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitCondition { library.later.value.isEmpty() }
    }

    @Test
    fun pressAndHold_hidesTheSite() {
        launch()
        compose.onNodeWithText(RUST).performTouchInput { longClick() }
        compose.awaitText(string(Res.string.story_menu_hide_detail))
        compose.onNodeWithText(string(Res.string.story_menu_hide_detail)).performClick()

        compose.awaitNoText(RUST)
        assertEquals(listOf("example.com"), hidden.hidden.value)
        assertEquals(emptyList<String>(), openedStories)
    }

    @Test
    fun swipeRight_saves_andUndoReverts() {
        launch()
        compose.onNodeWithText(RUST).performTouchInput { swipeRight() }
        compose.awaitText(string(Res.string.feed_saved_later))
        assertEquals(setOf("1"), library.later.value)
        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitCondition { library.later.value.isEmpty() }
    }

    @Test
    fun swipeLeft_marksRead_andUndoBringsThePickBack() {
        launch()
        compose.onNodeWithText(RUST).performTouchInput { swipeLeft() }
        compose.awaitText(string(Res.string.swipe_marked_read))
        compose.awaitNoText(RUST)
        assertEquals(setOf("1"), library.read.value)
        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitText(RUST)
        assertEquals(emptySet<String>(), library.read.value)
    }

    @Test
    fun swipes_areAccessibilityActions() {
        launch()
        val row =
            compose.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions) and hasClickAction() and
                    hasContentDescription(RUST, substring = true),
            )
        compose.performCustomAction(row, string(Res.string.swipe_read_later))
        assertEquals(setOf("1"), library.later.value)
        compose.performCustomAction(row, string(Res.string.swipe_mark_read))
        assertEquals(setOf("1"), library.read.value)
    }

    private companion object {
        const val RUST = "Rust compiler internals"
        const val BROWSER = "A new browser"
    }
}
