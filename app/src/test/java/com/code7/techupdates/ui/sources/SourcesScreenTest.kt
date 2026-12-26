package com.code7.techupdates.ui.sources

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.sources_about_maker_news
import com.code7.techupdates.resources.sources_about_maker_notes
import com.code7.techupdates.resources.sources_add
import com.code7.techupdates.resources.sources_failing_never
import com.code7.techupdates.resources.sources_failing_since
import com.code7.techupdates.resources.sources_hn_alone
import com.code7.techupdates.resources.sources_hn_off
import com.code7.techupdates.resources.sources_hn_on
import com.code7.techupdates.resources.sources_options
import com.code7.techupdates.resources.sources_remove
import com.code7.techupdates.resources.sources_rename
import com.code7.techupdates.resources.sources_section_hidden
import com.code7.techupdates.resources.sources_section_main
import com.code7.techupdates.resources.sources_section_more
import com.code7.techupdates.resources.sources_section_yours
import com.code7.techupdates.resources.sources_show_description
import com.code7.techupdates.resources.sources_title
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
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
    private var backs = 0
    private var adds = 0

    private fun launch(canAdd: Boolean = true) {
        val viewModel = SourcesViewModel(settings, hidden) { NOW }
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

    @Test
    fun firstVisit_onlyHackerNewsIsOn() {
        launch()
        heading(Res.string.sources_title)
        heading(Res.string.sources_section_main)
        heading(Res.string.sources_section_more)
        text(Res.string.sources_section_yours).assertDoesNotExist()
        text(Res.string.sources_section_hidden).assertDoesNotExist()
        text(Res.string.sources_hn_alone).assertExists()
        source("hn").assertIsOn()
        StarterSources.all.forEach { source(it.id).assertIsOff() }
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
    fun eachRow_isOneTouchSizedSwitch() {
        launch()
        (listOf(Source.HackerNews) + StarterSources.all).forEach {
            source(it.id)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
                .assertHeightIsAtLeast(48.dp)
        }
        source("lwn").performScrollTo().performClick()
        source("lwn").assertIsOn()
        assertEquals(
            listOf("hn", "lwn"),
            settings.sources.value
                .filter { it.enabled }
                .map { it.id },
        )
    }

    @Test
    fun hackerNewsOn_promisesMySitesOnlyWithAnotherSiteOn() {
        launch()
        source("hn").performClick()
        source("hn").assertIsOff()
        text(Res.string.sources_hn_off).assertExists()
        source("hn").performClick()
        source("hn").assertIsOn()
        text(Res.string.sources_hn_alone).assertExists()
        text(Res.string.sources_hn_off).assertDoesNotExist()

        source("lwn").performScrollTo().performClick()
        text(Res.string.sources_hn_on).assertExists()
        text(Res.string.sources_hn_alone).assertDoesNotExist()

        source("hn").performScrollTo().performClick()
        text(Res.string.sources_hn_off).assertExists()
        text(Res.string.sources_hn_on).assertDoesNotExist()
    }

    @Test
    fun aFailingSource_saysWhenItLastWorked_onlyWhileItIsOn() {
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
        // The dialog's button; the menu is closed.
        text(Res.string.sources_remove).performClick()

        source(Custom.id).assertDoesNotExist()
        text(Res.string.sources_section_yours).assertDoesNotExist()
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
