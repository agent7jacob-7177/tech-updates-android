package com.code7.techupdates.ui.feed

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.feed_saved_later
import com.code7.techupdates.resources.feed_tab_latest
import com.code7.techupdates.resources.feed_tab_top
import com.code7.techupdates.resources.feed_undo
import com.code7.techupdates.resources.swipe_marked_read
import com.code7.techupdates.resources.topic_all
import com.code7.techupdates.resources.topic_security
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.FeedbackEvent.FAILED
import com.code7.techupdates.ui.feedback.FeedbackEvent.READ
import com.code7.techupdates.ui.feedback.FeedbackEvent.REFRESHED
import com.code7.techupdates.ui.feedback.FeedbackEvent.SAVED
import com.code7.techupdates.ui.feedback.FeedbackEvent.SELECT
import com.code7.techupdates.ui.feedback.FeedbackEvent.TICK
import com.code7.techupdates.ui.feedback.FeedbackEvent.UNSAVED
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.RecordingTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.string
import org.jetbrains.compose.resources.StringResource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedSoundsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val source = FakeFeedSource()
    private val library = FakeLibrary()
    private val feedback = RecordingTouchFeedback()
    private var receipt by mutableStateOf<ReadReceipt?>(null)

    private fun launch() {
        val feed = FeedViewModel(source, library, FakeLearner(), FakeSettings(), nowEpochSec = { 5_000L })
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalTouchFeedback provides feedback) {
                    FeedRoute(
                        onOpenStory = {},
                        onOpenComments = {},
                        readFromReader = receipt,
                        onReadFromReaderShown = { receipt = null },
                        viewModel = feed,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertHeard(vararg events: FeedbackEvent) {
        compose.waitForIdle()
        assertEquals(events.toList(), feedback.events)
    }

    private fun click(label: StringResource) = compose.onNode(hasText(string(label)) and hasClickAction())

    private fun pull() {
        val requests = source.requests.size
        compose.onNodeWithText("Story 1").performTouchInput { swipe(center, center + Offset(0f, PULL)) }
        compose.awaitCondition { source.requests.size > requests }
    }

    @Test
    fun swipeRight_ticksAndSaves_andUndoUnsaves() {
        launch()
        compose.onNodeWithText("Story 1").performTouchInput { swipeRight() }
        compose.awaitText(string(Res.string.feed_saved_later))
        assertHeard(TICK, SAVED)

        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        assertHeard(TICK, SAVED, UNSAVED)
    }

    @Test
    fun swipeRight_onASavedStory_unsaves_andUndoSaves() {
        library.later.value = setOf("1")
        launch()
        compose.onNodeWithText("Story 1").performTouchInput { swipeRight() }
        compose.awaitText(string(Res.string.feed_undo))
        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        assertHeard(TICK, UNSAVED, SAVED)
    }

    @Test
    fun swipeLeft_marksRead_andUndoSelects() {
        launch()
        compose.onNodeWithText("Story 1").performTouchInput { swipeLeft() }
        compose.awaitText(string(Res.string.swipe_marked_read))
        assertHeard(TICK, READ)

        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        assertHeard(TICK, READ, SELECT)
    }

    @Test
    fun aReceiptFromTheReader_isSilent_butItsUndoSelects() {
        launch()
        receipt = ReadReceipt(story("9"), wasLater = false)
        compose.awaitText(string(Res.string.swipe_marked_read))
        assertHeard()

        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        assertHeard(SELECT)
    }

    @Test
    fun openingAStoryInTheReader_isSilent() {
        launch()
        compose.onNodeWithText("Story 1").performClick()
        assertHeard()
    }

    @Test
    fun anotherTabOrTopic_selects_andTheChosenOneIsSilent() {
        launch()
        click(Res.string.feed_tab_top).performClick()
        click(Res.string.topic_all).performClick()
        assertHeard()

        click(Res.string.feed_tab_latest).performClick()
        click(Res.string.topic_security).performScrollTo().performClick()
        assertHeard(SELECT, SELECT)
    }

    @Test
    fun pull_withANewStory_isRefreshed() {
        launch()
        assertHeard()
        source.responses[0] = Result.success(page("3", "1", "2"))
        pull()
        assertHeard(REFRESHED)
    }

    @Test
    fun pull_withAnUnchangedList_isSilent() {
        launch()
        pull()
        assertHeard()
    }

    @Test
    fun pull_thatGetsOnlySavedStories_fails() {
        launch()
        source.responses[0] = Result.success(page("1", "2", offline = true))
        pull()
        assertHeard(FAILED)
    }

    @Test
    fun retry_failsAgain_thenSucceedsInSilence() {
        source.responses[0] = Result.failure(IOException("offline"))
        launch()
        // The first load failed by itself.
        assertHeard()

        compose.onNodeWithText(string(Res.string.feed_retry)).performClick()
        assertHeard(FAILED)

        source.responses[0] = Result.success(page("1", "2"))
        compose.onNodeWithText(string(Res.string.feed_retry)).performClick()
        compose.awaitText("Story 1")
        assertHeard(FAILED)
    }

    @Test
    fun retryOfTheNextPage_thatFailsAgain_isFailed() {
        source.responses[0] = Result.success(page("1", "2", nbPages = 2))
        launch()
        // The footer asked for the next page by itself.
        compose.awaitText(string(Res.string.feed_retry))
        assertHeard()

        compose.onNodeWithText(string(Res.string.feed_retry)).performClick()
        assertHeard(FAILED)
    }

    @Test
    fun theSiteFilter_selectsAnotherSiteOnly() {
        val sites = listOf(SiteUi("hn", "Hacker News", "ycombinator.com"), SiteUi("lwn", "LWN", "lwn.net"))
        val chosen = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalTouchFeedback provides feedback) {
                SiteList(sites, "lwn") { chosen += it }
            }
        }
        compose.onNodeWithTag("news-source-lwn").performClick()
        assertHeard()
        compose.onNodeWithTag("news-source-all").performClick()
        compose.onNodeWithTag("news-source-hn").performClick()
        assertHeard(SELECT, SELECT)
        assertEquals(listOf("lwn", "", "hn"), chosen)
    }

    private companion object {
        const val PULL = 1_500f
    }
}
