package com.code7.techupdates.ui.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.data.FakeSiteCheck
import com.code7.techupdates.data.FakeSourceDiscovery
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.RecordingTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import kotlinx.coroutines.CoroutineScope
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
class SourcesSoundsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val feedback = RecordingTouchFeedback()
    private val settings = FakeSourceSettings()

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalTouchFeedback provides feedback, content = content)
            }
        }
        compose.waitForIdle()
    }

    private fun assertHeard(vararg events: FeedbackEvent) {
        compose.waitForIdle()
        assertEquals(events.toList(), feedback.events)
    }

    @Test
    fun aSiteSwitch_selects_bothWays() {
        val model = SourcesViewModel(settings, FakeHiddenSites(), nowEpochSec = { 100L })
        show { SourcesRoute({}, null, model) }
        assertHeard()
        compose.onNodeWithTag("source-hn").performClick()
        compose.onNodeWithTag("source-hn").performClick()
        assertHeard(FeedbackEvent.SELECT, FeedbackEvent.SELECT)
    }

    @Test
    fun onlyTryAgain_thatFailsAgain_isFailed() {
        val discovery = FakeSourceDiscovery(Discovery.Failed(FeedFailure.TIMEOUT))
        val model =
            AddSourceViewModel(
                discovery,
                settings,
                FakeFeedStories(),
                FakeSiteCheck(),
                CoroutineScope(Dispatchers.Unconfined),
            ) { 100L }
        show { AddSourceRoute({}, model) }
        compose.onNodeWithTag("add-source-address").performTextInput("example.com")
        compose.onNodeWithTag("add-source-address").performImeAction()
        assertHeard()

        compose.onNodeWithTag("add-source-retry").performScrollTo().performClick()
        assertHeard(FeedbackEvent.FAILED)
        assertEquals(2, discovery.inputs.size)
    }
}
