package com.code7.techupdates.ui.sources

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.data.FakeSiteCheck
import com.code7.techupdates.data.FakeSourceDiscovery
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.add_source_anyway
import com.code7.techupdates.resources.add_source_checking
import com.code7.techupdates.resources.add_source_failed_timeout
import com.code7.techupdates.resources.add_source_invalid
import com.code7.techupdates.resources.add_source_limit
import com.code7.techupdates.resources.add_source_no_feed_title
import com.code7.techupdates.resources.add_source_refused
import com.code7.techupdates.resources.add_source_refused_title
import com.code7.techupdates.resources.add_source_unusable_title
import com.code7.techupdates.resources.add_source_wait
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.compose.resources.StringResource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val Site =
    Source("c-1", "Example", "https://example.com", "https://example.com/feed", SourceKind.CUSTOM, enabled = true)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AddSourceScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val discovery = FakeSourceDiscovery()
    private val settings = FakeSourceSettings()
    private val check = FakeSiteCheck()
    private var closed = 0

    private fun launch() {
        val background = CoroutineScope(Dispatchers.Unconfined)
        val model = AddSourceViewModel(discovery, settings, FakeFeedStories(), check, background) { 100L }
        compose.setContent {
            Code7Theme(dynamicColor = false) { AddSourceRoute({ closed++ }, model) }
        }
        compose.waitForIdle()
    }

    private fun enter(address: String) {
        compose.onNodeWithTag("add-source-address").performTextInput(address)
        compose.onNodeWithTag("add-source-address").performImeAction()
        compose.waitForIdle()
    }

    private fun shows(
        res: StringResource,
        vararg args: Any,
    ) = compose.onNodeWithText(string(res, *args), substring = true, useUnmergedTree = true).assertExists()

    @Test
    fun findingNeedsAnAddress() {
        launch()
        compose.onNodeWithTag("add-source-find").assertIsNotEnabled()
        compose.onNodeWithTag("add-source-address").performTextInput("example.com")
        compose.onNodeWithTag("add-source-find").assertIsEnabled()
    }

    @Test
    fun theFoundSiteIsAddedOnConfirmAndTheScreenCloses() {
        discovery.result = Discovery.Found(Site, storyCount = 2, latest = emptyList())
        launch()
        enter("example.com")
        compose.onNodeWithText("example.com · 2 stories").assertExists()
        assertEquals(0, closed)

        compose.onNodeWithTag("add-source-confirm").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(1, closed)
        assertEquals(
            Site.id,
            settings.sources.value
                .last()
                .id,
        )
    }

    @Test
    fun aRefusingSiteSaysSoAndCanStillBeAdded() {
        discovery.result = Discovery.Found(Site, storyCount = 2, latest = emptyList())
        check.result = SiteCheckResult.REFUSED
        launch()
        enter("example.com")
        shows(Res.string.add_source_refused_title)
        shows(Res.string.add_source_refused, "Example", "example.com")

        compose.onNodeWithText(string(Res.string.add_source_anyway)).performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(1, closed)
        assertEquals(
            false,
            settings.sources.value
                .last()
                .readsInApp,
        )
    }

    @Test
    fun whileTheCheckRunsTheScreenSaysSo() {
        discovery.result = Discovery.Found(Site, storyCount = 2, latest = emptyList())
        check.answer = CompletableDeferred()
        launch()
        enter("example.com")
        shows(Res.string.add_source_checking)
        compose.onNodeWithTag("add-source-confirm").assertIsEnabled()
    }

    @Test
    fun eachAnswerWithoutASiteSaysWhy() {
        launch()
        val answers =
            listOf(
                Discovery.NoFeed("a.example") to { shows(Res.string.add_source_no_feed_title, "a.example") },
                Discovery.NoFeed("b.example", unusableFeed = true) to
                    { shows(Res.string.add_source_unusable_title, "b.example") },
                Discovery.InvalidAddress to { shows(Res.string.add_source_invalid) },
                Discovery.Failed(FeedFailure.TIMEOUT) to { shows(Res.string.add_source_failed_timeout) },
                Discovery.RateLimited(60) to { shows(Res.string.add_source_wait) },
            )
        answers.forEachIndexed { index, (result, check) ->
            discovery.result = result
            enter("$index")
            check()
        }
    }

    @Test
    fun atTheLimitThereIsNoField() {
        settings.sources.value = (1..20).map { Site.copy(id = "c-$it", feedUrl = "https://$it.example/feed") }
        launch()
        shows(Res.string.add_source_limit)
        compose.onNodeWithTag("add-source-address").assertDoesNotExist()
    }
}
