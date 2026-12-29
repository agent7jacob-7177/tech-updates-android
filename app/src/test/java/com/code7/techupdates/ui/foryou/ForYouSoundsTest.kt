package com.code7.techupdates.ui.foryou

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.topic_all
import com.code7.techupdates.resources.topic_programming
import com.code7.techupdates.ui.feed.FakeLibrary
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.FeedbackEvent.FAILED
import com.code7.techupdates.ui.feedback.FeedbackEvent.REFRESHED
import com.code7.techupdates.ui.feedback.FeedbackEvent.SELECT
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.RecordingTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ForYouSoundsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val library = FakeLibrary()
    private val learner = FakeLearnerData()
    private val candidates = FakeCandidates(listOf(story("1", "Rust story")))
    private val feedback = RecordingTouchFeedback()

    private fun launch() {
        val picks = ForYouViewModel(candidates, library, learner, computeDispatcher = Dispatchers.Main)
        val browse = ForYouBrowseViewModel(library, learner)
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalTouchFeedback provides feedback) {
                    ForYouRoute(onOpenStory = {}, onOpenComments = {}, viewModel = picks, browseViewModel = browse)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertHeard(vararg events: FeedbackEvent) {
        compose.waitForIdle()
        assertEquals(events.toList(), feedback.events)
    }

    private fun pull() {
        val requests = candidates.requests.size
        compose.onNodeWithText("Rust story").performTouchInput { swipe(center, center + Offset(0f, PULL)) }
        compose.awaitCondition { candidates.requests.size > requests }
    }

    @Test
    fun pull_isSilentWithoutANewStory_refreshedWithOne_andFailedOffline() {
        launch()
        compose.awaitText("Rust story")
        pull()
        assertHeard()

        candidates.stories += story("2", "Browser story")
        pull()
        compose.awaitText("Browser story")
        assertHeard(REFRESHED)

        candidates.failing = { true }
        pull()
        assertHeard(REFRESHED, FAILED)
    }

    @Test
    fun retry_thatFailsAgain_isFailed() {
        candidates.failing = { true }
        launch()
        compose.awaitText(string(Res.string.feed_retry))
        assertHeard()

        compose.onNodeWithText(string(Res.string.feed_retry)).performClick()
        assertHeard(FAILED)
    }

    @Test
    fun anotherTopic_selects_andTheChosenOneIsSilent() {
        launch()

        fun chip(label: String) = compose.onNode(hasText(label) and hasClickAction() and isSelectable())
        chip(string(Res.string.topic_all)).performClick()
        assertHeard()
        chip(string(Res.string.topic_programming)).performScrollTo().performClick()
        assertHeard(SELECT)
    }

    private companion object {
        const val PULL = 1_500f
    }
}
