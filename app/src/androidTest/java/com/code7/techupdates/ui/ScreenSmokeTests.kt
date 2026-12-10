package com.code7.techupdates.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.MainActivity
import com.code7.techupdates.recommender.Ranking
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_error_title
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.for_you_progress
import com.code7.techupdates.resources.for_you_teach_title
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.library_later_empty_title
import com.code7.techupdates.resources.nav_for_you
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.resources.nav_settings
import com.code7.techupdates.resources.reader_open_original
import com.code7.techupdates.resources.settings_section_appearance
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One smoke test per screen: the real [MainActivity] and navigation graph on top of [FakeAppRule]. */
@RunWith(AndroidJUnit4::class)
class ScreenSmokeTests {
    @get:Rule(order = 0)
    val fakeApp = FakeAppRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun launch_showsNewsFeed() {
        compose.enableAccessibilityChecks()
        await(hasText(FakeAppRule.FIRST_STORY))
        await(hasText(FakeAppRule.SECOND_STORY))
        clickable(Res.string.nav_news).assertIsSelected()
    }

    @Test
    @Offline
    fun launch_offline_showsErrorState() {
        compose.enableAccessibilityChecks()
        await(hasText(string(Res.string.feed_error_title)))
        clickable(Res.string.feed_retry).assertIsDisplayed()
        clickable(Res.string.nav_news).assertIsSelected()
    }

    @Test
    fun openFirstStory_showsReader_andBackReturnsToNews() {
        compose.enableAccessibilityChecks()
        await(hasText(FakeAppRule.FIRST_STORY))
        compose.onNode(hasText(FakeAppRule.FIRST_STORY)).performClick()

        await(hasText(FakeAppRule.ARTICLE_TEXT, substring = true))
        await(hasContentDescription(string(Res.string.reader_open_original)))
        // The reader is full screen; this also waits for the feed to leave after the transition.
        awaitGone(hasText(string(Res.string.nav_library)))

        compose.onNode(hasContentDescription(string(Res.string.icon_back))).performClick()
        awaitGone(hasContentDescription(string(Res.string.reader_open_original)))
        await(hasText(string(Res.string.nav_library)))
        clickable(Res.string.nav_news).assertIsSelected()
    }

    @Test
    fun bottomBar_opensLibrary_andReturnsToNews() {
        compose.enableAccessibilityChecks()
        await(hasText(FakeAppRule.FIRST_STORY))
        clickable(Res.string.nav_library).performClick()
        await(hasText(string(Res.string.library_later_empty_title)))
        awaitGone(hasText(FakeAppRule.FIRST_STORY))
        clickable(Res.string.nav_library).assertIsSelected()

        clickable(Res.string.nav_news).performClick()
        await(hasText(FakeAppRule.FIRST_STORY))
        clickable(Res.string.nav_news).assertIsSelected()
    }

    @Test
    fun forYouTab_showsColdStartPanel() {
        compose.enableAccessibilityChecks()
        await(hasText(FakeAppRule.FIRST_STORY))
        clickable(Res.string.nav_for_you).performClick()

        await(hasText(string(Res.string.for_you_teach_title)))
        await(hasText(string(Res.string.for_you_progress, 0, Ranking.MIN_SIGNALS)))
        clickable(Res.string.nav_for_you).assertIsSelected()
    }

    @Test
    fun bottomBar_opensSettings() {
        compose.enableAccessibilityChecks()
        await(hasText(FakeAppRule.FIRST_STORY))
        clickable(Res.string.nav_settings).performClick()

        await(hasText(string(Res.string.settings_section_appearance)))
        compose.onNode(hasText(string(Res.string.settings_section_appearance))).assertIsDisplayed()
        clickable(Res.string.nav_settings).assertIsSelected()
    }

    private fun string(
        res: StringResource,
        vararg args: Any,
    ): String = runBlocking { getString(res, *args) }

    private fun clickable(label: StringResource) = compose.onNode(hasText(string(label)) and hasClickAction())

    /** Waits for work outside Compose's clock (Ktor, Room, Markdown parsing) to show a matching node. */
    private fun await(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun awaitGone(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }

    private companion object {
        /** Generous: software-rendered CI emulators can stall for seconds. */
        const val TIMEOUT_MILLIS = 30_000L
    }
}
