package com.code7.techupdates.ui.feedback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.local.FeedbackPrefs
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProvideTouchFeedbackTest {
    @get:Rule
    val compose = createComposeRule()

    private class Output : FeedbackOutput {
        val calls = mutableListOf<String>()

        override fun playSound(file: String) {
            calls += file
        }

        override fun vibrate(vibration: Vibration) {
            calls += vibration.name
        }

        override fun release() {
            calls += "release"
        }
    }

    private val output = Output()
    private val prefs = MutableSharedFlow<FeedbackPrefs>(replay = 1)
    private var shown by mutableStateOf(true)
    private lateinit var feedback: TouchFeedback

    private fun launch() {
        compose.setContent {
            if (shown) {
                ProvideTouchFeedback(prefs, output) { feedback = LocalTouchFeedback.current }
            }
        }
        compose.waitForIdle()
    }

    private fun store(
        sounds: Boolean,
        vibration: Boolean,
    ) {
        prefs.tryEmit(FeedbackPrefs(sounds, vibration))
        compose.waitForIdle()
    }

    /** What reaches the players when [event] is played. */
    private fun played(event: FeedbackEvent): List<String> {
        output.calls.clear()
        compose.runOnIdle { feedback.play(event) }
        return output.calls.toList()
    }

    @Test
    fun nothingPlaysUntilTheStoredSwitchesAreRead_thenTheyAreObeyed() {
        launch()
        assertEquals(emptyList<String>(), played(FeedbackEvent.SELECT))
        store(sounds = true, vibration = false)
        assertEquals(listOf("page.wav"), played(FeedbackEvent.PAGE))
        store(sounds = false, vibration = true)
        assertEquals(listOf("SOFT"), played(FeedbackEvent.SAVED))
        store(sounds = false, vibration = false)
        assertEquals(emptyList<String>(), played(FeedbackEvent.READ))
    }

    @Test
    fun thePlayersAreReleasedWhenItLeaves() {
        launch()
        assertEquals(emptyList<String>(), output.calls)
        shown = false
        compose.waitForIdle()
        assertEquals(listOf("release"), output.calls)
    }
}
