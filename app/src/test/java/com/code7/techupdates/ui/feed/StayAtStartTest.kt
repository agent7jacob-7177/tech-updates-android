package com.code7.techupdates.ui.feed

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What arrives after the first frame must not sit out of sight before the first item (task 2622). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StayAtStartTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun aLeadingChipThatComesLater_isAtTheStartOfTheRow() {
        var sitesRead by mutableStateOf(false)
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                TopicChips("", {}, leading = if (sitesRead) ({ Text("Sites") }) else null)
            }
        }
        compose.waitForIdle()

        sitesRead = true
        compose.waitForIdle()

        compose.onNodeWithText("Sites").assertIsDisplayed().assertLeftPositionInRootIsEqualTo(16.dp)
    }

    @Test
    fun storiesThatComeAboveTheFirstRow_areOnScreen() {
        // Enough rows to fill the window: a list too short to scroll has nothing to hide.
        val first = (2..30).map { "$it" }
        var ids by mutableStateOf(first)
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                FeedScreen(FeedUiState(content = stories(ids)), FeedActions())
            }
        }
        compose.waitForIdle()

        ids = listOf("1") + first
        compose.waitForIdle()

        compose.onNodeWithText("Story 1").assertIsDisplayed()
    }

    private fun stories(ids: List<String>) =
        FeedContent.Stories(
            cards = ids.map { story(it).toCard(false) },
            hiddenCount = 0,
            showFeatured = false,
            canLoadMore = false,
            isAppending = false,
            appendFailed = false,
            offlineSinceEpochSec = null,
            nowEpochSec = 2_000L,
        )
}
