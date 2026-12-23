package com.code7.techupdates.ui.foryou

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.recommender.Ranking
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.for_you_cancel
import com.code7.techupdates.resources.for_you_progress
import com.code7.techupdates.resources.for_you_ready_title
import com.code7.techupdates.resources.for_you_reset
import com.code7.techupdates.resources.for_you_reset_confirm
import com.code7.techupdates.resources.for_you_status_cold
import com.code7.techupdates.resources.for_you_still_learning
import com.code7.techupdates.resources.for_you_teach_summary
import com.code7.techupdates.resources.for_you_teach_title
import com.code7.techupdates.resources.story_row_why
import com.code7.techupdates.resources.story_row_why_mark
import com.code7.techupdates.resources.story_row_why_separator
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.Contrast
import com.code7.techupdates.ui.theme.DarkColors
import com.code7.techupdates.ui.theme.LightColors
import com.code7.techupdates.ui.theme.contrast
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiFixtures
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
import org.jetbrains.compose.resources.StringResource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ForYouListTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var resets = 0

    private fun show(state: ForYouUiState) =
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                ForYouList(state, ForYouActions(onReset = { resets++ }), FeedActions(), UiFixtures.FOR_YOU_NOW)
            }
        }

    private fun dialogButton(label: StringResource) =
        compose.onNode(hasText(string(label)) and hasAnyAncestor(isDialog()))

    private fun assertNotReady(progress: Int) {
        compose.onNodeWithText(string(Res.string.for_you_teach_title)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.for_you_progress, progress, Ranking.MIN_SIGNALS)).assertIsDisplayed()
        compose
            .onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(progress.toFloat() / Ranking.MIN_SIGNALS, 0f..1f)))
            .assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.for_you_status_cold)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.for_you_teach_summary)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.for_you_ready_title)).assertDoesNotExist()
        compose.onNodeWithText(string(Res.string.for_you_reset)).assertDoesNotExist()
    }

    @Test
    fun coldStart_showsAnEmptyProgressMeter() {
        show(UiFixtures.forYouNew)
        assertNotReady(progress = 0)
    }

    @Test
    fun learning_showsProgressMeter() {
        show(UiFixtures.forYouCold)
        assertNotReady(progress = 2)
    }

    @Test
    fun ready_withoutInterestsYet_saysStillLearning() {
        val insights = Insights(isReady = true, positives = 3, interests = emptyList())
        show(UiFixtures.forYouRanked.copy(insights = insights))
        compose.onNodeWithText(string(Res.string.for_you_ready_title)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.for_you_still_learning)).assertIsDisplayed()
    }

    @Test
    fun ready_showsInterestsCountAndWhyLine() {
        show(UiFixtures.forYouRanked)
        compose.onNodeWithText(string(Res.string.for_you_ready_title)).assertIsDisplayed()
        compose.onNodeWithText("Learned from 12 stories, on this device only.").assertIsDisplayed()
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(1f, 0f..1f))).assertDoesNotExist()
        compose.onNodeWithText("2 picks ranked for you · updated 2m ago").assertIsDisplayed()
        compose.onNodeWithText("openai.com").assertIsDisplayed()
        val reasons = "AI" + string(Res.string.story_row_why_separator) + "anthropic.com"
        val why = string(Res.string.story_row_why_mark) + " " + string(Res.string.story_row_why, reasons)
        compose.onNodeWithText(why).assertIsDisplayed()
    }

    @Test
    fun reset_asksForConfirmation_andCancelKeepsLearning() {
        show(UiFixtures.forYouRanked)
        compose.onNodeWithText(string(Res.string.for_you_reset)).performClick()
        compose.onNodeWithText(string(Res.string.for_you_reset_confirm)).assertIsDisplayed()

        dialogButton(Res.string.for_you_cancel).performClick()
        compose.onNodeWithText(string(Res.string.for_you_reset_confirm)).assertDoesNotExist()
        assertEquals(0, resets)
    }

    @Test
    fun reset_isAFullTouchTarget() {
        show(UiFixtures.forYouRanked)
        compose
            .onNodeWithText(string(Res.string.for_you_reset))
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun panelText_isReadableOnItsTint() {
        listOf(LightColors, DarkColors).forEach { scheme ->
            listOf(scheme.onSurface, scheme.onSurfaceVariant).forEach {
                val ratio = contrast(it, scheme.panelTint())
                assertTrue("$ratio:1", ratio >= Contrast.MIN_TEXT)
            }
        }
    }

    @Test
    fun reset_confirmed_resets() {
        show(UiFixtures.forYouRanked)
        compose.onNodeWithText(string(Res.string.for_you_reset)).performClick()
        dialogButton(Res.string.for_you_reset).performClick()
        compose.onNodeWithText(string(Res.string.for_you_reset_confirm)).assertDoesNotExist()
        assertEquals(1, resets)
    }
}
