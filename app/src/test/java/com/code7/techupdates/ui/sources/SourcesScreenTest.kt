package com.code7.techupdates.ui.sources

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.sources_about_hn
import com.code7.techupdates.resources.sources_about_maker_news
import com.code7.techupdates.resources.sources_about_maker_notes
import com.code7.techupdates.resources.sources_add
import com.code7.techupdates.resources.sources_add_description
import com.code7.techupdates.resources.sources_cancel
import com.code7.techupdates.resources.sources_check_again
import com.code7.techupdates.resources.sources_check_unknown
import com.code7.techupdates.resources.sources_checking
import com.code7.techupdates.resources.sources_failing_never
import com.code7.techupdates.resources.sources_failing_since
import com.code7.techupdates.resources.sources_opens_outside
import com.code7.techupdates.resources.sources_options
import com.code7.techupdates.resources.sources_remove
import com.code7.techupdates.resources.sources_remove_message_added
import com.code7.techupdates.resources.sources_remove_message_bundled
import com.code7.techupdates.resources.sources_remove_message_hn
import com.code7.techupdates.resources.sources_rename
import com.code7.techupdates.resources.sources_section_hidden
import com.code7.techupdates.resources.sources_section_suggested
import com.code7.techupdates.resources.sources_section_yours
import com.code7.techupdates.resources.sources_show_description
import com.code7.techupdates.resources.sources_title
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val NOW = 100_000L

private val Custom =
    Source("c-1", "Example", "https://www.example.com", "https://example.com/feed", SourceKind.CUSTOM, enabled = true)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SourcesScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val settings = FakeSourceSettings()
    private val hidden = FakeHiddenSites()
    private val check = StubSiteCheck()
    private var backs = 0
    private var adds = 0

    private fun launch(canAdd: Boolean = true) {
        val viewModel = SourcesViewModel(settings, hidden, check, nowEpochSec = { NOW })
        val onAdd: (() -> Unit)? = if (canAdd) ({ adds++ }) else null
        compose.setContent {
            Code7Theme(dynamicColor = false) { SourcesRoute({ backs++ }, onAdd, viewModel) }
        }
        compose.waitForIdle()
    }

    private fun source(id: String) = compose.onNodeWithTag("source-$id")

    private fun text(
        res: StringResource,
        vararg args: Any,
    ) = compose.onNodeWithText(string(res, *args))

    private fun heading(res: StringResource) = compose.onNodeWithText(string(res)).assert(isHeading())

    private fun addCustom() {
        settings.sources.value = listOf(Source.HackerNews) + StarterSources.all + Custom
    }

    private fun follow(vararg ids: String) {
        settings.sources.value = settings.sources.value.map { it.copy(enabled = it.enabled || it.id in ids) }
        runBlocking { ids.forEach { settings.setEnabled(it, true) } }
    }

    private fun menu(id: String) = compose.onNodeWithTag("source-menu-$id")

    @Test
    fun firstVisit_hasHackerNewsAsYourSite_andTheStartersSuggested() {
        launch()
        heading(Res.string.sources_title)
        heading(Res.string.sources_section_yours)
        heading(Res.string.sources_section_suggested)
        text(Res.string.sources_section_hidden).assertDoesNotExist()
        text(Res.string.sources_about_hn).assertExists()
        source("hn").assertIsOn()
        StarterSources.all.forEach {
            compose.onNodeWithTag("source-add-${it.id}").assertExists()
            menu(it.id).assertDoesNotExist()
        }
    }

    @Test
    fun theMakersBlogs_sayWhoseTheyAre_andStartOn() {
        settings.sources.value = listOf(Source.HackerNews) + StarterSources.makers + StarterSources.all
        launch()
        source("jacobbennyjohn").assertIsOn()
        source("agent7").assertIsOn()
        text(Res.string.sources_about_maker_notes).assertExists()
        text(Res.string.sources_about_maker_news).assertExists()
    }

    @Test
    fun add_movesASuggestedSiteToYourSites_whereItsRowIsOneSwitch() {
        launch()
        compose
            .onNodeWithContentDescription(string(Res.string.sources_add_description, "LWN"))
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        compose.onNodeWithTag("source-add-lwn").assertDoesNotExist()
        compose.onNodeWithText("lwn.net").assertExists()
        source("lwn")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertHeightIsAtLeast(48.dp)
            .assertIsOn()
            .performClick()
        source("lwn").assertIsOff()
        source("hn").performScrollTo().performClick()
        source("hn").assertIsOff()
    }

    @Test
    fun aSiteThatOpensOutside_saysSo_followedOrSuggested() {
        launch()
        compose.onNodeWithTag("source-outside-verge", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("source-outside-conversation", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("source-add-verge").performScrollTo().performClick()
        compose.onNodeWithTag("source-add-conversation").performScrollTo().performClick()
        compose.onAllNodesWithText(string(Res.string.sources_opens_outside)).assertCountEquals(2)
        compose.onNodeWithTag("source-outside-hn", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun hackerNews_isRemovedAfterAsking_andSuggestedAgain() {
        launch()
        menu("hn").performClick()
        text(Res.string.sources_rename).assertDoesNotExist()
        text(Res.string.sources_check_again).assertDoesNotExist()
        text(Res.string.sources_remove).performClick()
        text(Res.string.sources_remove_message_hn).assertExists()
        text(Res.string.sources_remove).performClick()

        menu("hn").assertDoesNotExist()
        compose.onNodeWithTag("source-add-hn").assertExists()
        text(Res.string.sources_section_yours).assertDoesNotExist()
    }

    @Test
    fun aBundledSitesDialog_saysItCanBeAddedAgain() {
        follow("lwn")
        launch()
        menu("lwn").performScrollTo().performClick()
        text(Res.string.sources_remove).performClick()
        text(Res.string.sources_remove_message_bundled).assertExists()
        text(Res.string.sources_cancel).performClick()
        source("lwn").assertExists()
    }

    @Test
    fun checkAgain_showsThatItRunsAndWhatItFound() {
        follow("lwn", "verge")
        launch()
        menu("verge").performScrollTo().performClick()
        text(Res.string.sources_check_again).assertDoesNotExist()
        text(Res.string.sources_remove).performClick()
        text(Res.string.sources_cancel).performClick()

        menu("lwn").performScrollTo().performClick()
        text(Res.string.sources_check_again).performClick()
        text(Res.string.sources_checking).assertExists()
        check.answer(SiteCheckResult.UNKNOWN)
        compose.waitForIdle()
        text(Res.string.sources_check_unknown).assertExists()
        assertEquals(listOf("lwn"), check.asked)
    }

    @Test
    fun aFailingSource_saysWhenItLastWorked_onlyWhileItIsOn() {
        follow("lwn", "nasa", "eff")
        listOf("lwn", "nasa", "eff").forEach { id -> runBlocking { settings.setEnabled(id, false) } }
        settings.statuses.value =
            mapOf(
                "lwn" to SourceStatus(lastSuccessAtEpochSec = NOW - 3 * 3600, failing = true),
                "nasa" to SourceStatus(lastSuccessAtEpochSec = null, failing = true),
                "eff" to SourceStatus(lastSuccessAtEpochSec = null, failing = true),
            )
        launch()
        text(Res.string.sources_failing_since, "3h ago").assertDoesNotExist()

        source("lwn").performScrollTo().performClick()
        text(Res.string.sources_failing_since, "3h ago").assertExists()
        compose.onNodeWithTag("source-warning-lwn", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("source-warning-eff", useUnmergedTree = true).assertDoesNotExist()
        source("nasa").performScrollTo().performClick()
        text(Res.string.sources_failing_never).assertExists()
    }

    @Test
    fun back_andAddAWebsite_callTheirCallbacks() {
        launch()
        compose.onNodeWithContentDescription(string(Res.string.icon_back)).performClick()
        text(Res.string.sources_add).performScrollTo().performClick()
        assertEquals(1, backs)
        assertEquals(1, adds)
    }

    @Test
    fun withoutAnAddScreen_thereIsNoAddButton() {
        launch(canAdd = false)
        text(Res.string.sources_add).assertDoesNotExist()
    }

    /*
     * The "Rename" dialog itself is not composed here: on Robolectric a text field in an AlertDialog never lets
     * the main looper go idle. Saving the name is covered by SourcesViewModelTest.
     */
    @Test
    fun anAddedSite_showsItsHost_andItsMenuAsksToRename() {
        val asked = mutableListOf<String>()
        val state = SourcesUiState(isLoading = false, items = listOf(SourceItem(Custom)))
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                SourcesScreen(state, SourcesActions(onRequestRename = { asked += it }))
            }
        }
        heading(Res.string.sources_section_yours)
        compose.onNodeWithText("example.com").assertExists()
        compose
            .onNodeWithContentDescription(string(Res.string.sources_options, "Example"))
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        text(Res.string.sources_rename).performClick()

        assertEquals(listOf(Custom.id), asked)
    }

    @Test
    fun anAddedSite_canBeRemoved() {
        addCustom()
        launch()
        compose.onNodeWithTag("source-menu-${Custom.id}").performScrollTo().performClick()
        text(Res.string.sources_remove).performClick()
        text(Res.string.sources_remove_message_added).assertExists()
        // The dialog's button; the menu is closed.
        text(Res.string.sources_remove).performClick()

        source(Custom.id).assertDoesNotExist()
        compose.onNodeWithTag("source-add-${Custom.id}").assertDoesNotExist()
    }

    @Test
    fun aHiddenSite_canBeShownAgain() {
        hidden.hidden.value = listOf("twitter.com", "example.org")
        launch()
        heading(Res.string.sources_section_hidden)
        compose
            .onNodeWithContentDescription(string(Res.string.sources_show_description, "twitter.com"))
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        compose.onNodeWithText("twitter.com").assertDoesNotExist()
        assertEquals(listOf("example.org"), hidden.hidden.value)
    }
}
