package com.code7.techupdates.uitest

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.sources.AddSourceActions
import com.code7.techupdates.ui.sources.AddSourceScreen
import com.code7.techupdates.ui.sources.AddSourceUiState
import com.code7.techupdates.ui.sources.CheckState
import com.code7.techupdates.ui.sources.Lookup
import com.code7.techupdates.ui.sources.SourceItem
import com.code7.techupdates.ui.sources.SourcesActions
import com.code7.techupdates.ui.sources.SourcesScreen
import com.code7.techupdates.ui.sources.SourcesUiState
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private object Clock {
    const val NOW = 100_000L
    const val THREE_HOURS = 3 * 3600L
}

private val Added =
    Source(
        "c-1",
        "Ars Technica",
        "https://arstechnica.com",
        "https://arstechnica.com/feed/",
        SourceKind.CUSTOM,
        enabled = true,
    )

private fun items(
    on: Set<String>,
    added: List<Source> = emptyList(),
) = (listOf(Source.HackerNews) + StarterSources.all).map { SourceItem(it.copy(enabled = it.id in on)) } +
    added.map { SourceItem(it) }

/** Mockup 2 (`?only=1`): how everyone starts. */
private val FirstVisit = SourcesUiState(isLoading = false, items = items(on = emptySet()), nowEpochSec = Clock.NOW)

/** Mockup 5 (`?only=4`): in use. */
private val InUse =
    SourcesUiState(
        isLoading = false,
        items = items(on = setOf("hn", "verge", "lwn", "nasa"), added = listOf(Added)),
        hidden = listOf("twitter.com"),
        nowEpochSec = Clock.NOW,
    )

/** Hacker News off, and two sources that stopped updating. */
private val Trouble =
    SourcesUiState(
        isLoading = false,
        items =
            items(on = setOf("verge", "lwn")).map {
                when (it.source.id) {
                    "verge" -> it.copy(status = SourceStatus(Clock.NOW - Clock.THREE_HOURS, failing = true))
                    "lwn" -> it.copy(status = SourceStatus(null, failing = true))
                    else -> it
                }
            },
        nowEpochSec = Clock.NOW,
    )

private val Preview =
    Discovery.Found(
        Added,
        storyCount = 20,
        latest =
            listOf(4L, 20L, 26L).mapIndexed { index, hours ->
                Story(
                    id = "f:c-1:$index",
                    title = "A headline long enough to need a second line of the preview card, number $index",
                    url = "https://arstechnica.com/$index",
                    author = "",
                    points = 0,
                    numComments = 0,
                    createdAtEpochSec = Clock.NOW - hours * 3600,
                    storyText = null,
                    sourceId = "c-1",
                )
            },
    )

private val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))

abstract class SourcesScreenshotBase(
    private val prefix: String,
) {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    /** [scrolledTo] is the tag of a node to scroll into view first. */
    protected fun capture(
        name: String,
        theme: ThemeMode,
        state: SourcesUiState,
        scrolledTo: String? = null,
    ) {
        compose.setContent {
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                SourcesScreen(state, SourcesActions(onAddWebsite = {}))
            }
        }
        compose.waitForIdle()
        if (scrolledTo != null) compose.onNodeWithTag(scrolledTo).performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${prefix}sources${name}_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }
}

/** Mockups 3 and 4: "Add a website" with a preview, and without a feed. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AddSourceScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun capture(
        name: String,
        theme: ThemeMode,
        address: String,
        discovery: Discovery,
        check: CheckState? = null,
    ) {
        compose.setContent {
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                val state = AddSourceUiState(Lookup.Answer(discovery), nowEpochSec = Clock.NOW, check = check)
                AddSourceScreen(state, AddSourceActions(), initialAddress = address)
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/add_source_${name}_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }

    private fun found(theme: ThemeMode) = checked("found", theme, CheckState.Done(SiteCheckResult.READABLE))

    private fun refused(theme: ThemeMode) = checked("refused", theme, CheckState.Done(SiteCheckResult.REFUSED))

    private fun unchecked(theme: ThemeMode) = checked("unchecked", theme, CheckState.Done(SiteCheckResult.UNKNOWN))

    private fun checking(theme: ThemeMode) = checked("checking", theme, CheckState.Running)

    private fun checked(
        name: String,
        theme: ThemeMode,
        check: CheckState,
    ) = capture(name, theme, "arstechnica.com", Preview, check)

    private fun noFeed(theme: ThemeMode) = capture("no_feed", theme, "bloomberg.com", Discovery.NoFeed("bloomberg.com"))

    @Test fun found_light() = found(ThemeMode.LIGHT)

    @Test fun found_dark() = found(ThemeMode.DARK)

    @Test fun refused_light() = refused(ThemeMode.LIGHT)

    @Test fun refused_dark() = refused(ThemeMode.DARK)

    @Test fun unchecked_light() = unchecked(ThemeMode.LIGHT)

    @Test fun unchecked_dark() = unchecked(ThemeMode.DARK)

    @Test fun checking_light() = checking(ThemeMode.LIGHT)

    @Test fun checking_dark() = checking(ThemeMode.DARK)

    @Test fun noFeed_light() = noFeed(ThemeMode.LIGHT)

    @Test fun noFeed_dark() = noFeed(ThemeMode.DARK)
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SourcesScreenshotTest : SourcesScreenshotBase("") {
    private fun inUse(theme: ThemeMode) = capture("_in_use", theme, InUse, scrolledTo = "sources-show-twitter.com")

    @Test fun firstVisit_light() = capture("", ThemeMode.LIGHT, FirstVisit)

    @Test fun firstVisit_dark() = capture("", ThemeMode.DARK, FirstVisit)

    @Test fun inUse_light() = inUse(ThemeMode.LIGHT)

    @Test fun inUse_dark() = inUse(ThemeMode.DARK)

    @Test fun trouble_light() = capture("_failing", ThemeMode.LIGHT, Trouble)

    @Test fun trouble_dark() = capture("_failing", ThemeMode.DARK, Trouble)
}

/** An 11" tablet or iPad held upright: one centred column. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SourcesTabletPortraitScreenshotTest : SourcesScreenshotBase("tablet_portrait_") {
    @Test fun inUse_light() = capture("", ThemeMode.LIGHT, InUse)

    @Test fun inUse_dark() = capture("", ThemeMode.DARK, InUse)
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SourcesTabletLandscapeScreenshotTest : SourcesScreenshotBase("tablet_landscape_") {
    @Test fun inUse_light() = capture("", ThemeMode.LIGHT, InUse)

    @Test fun inUse_dark() = capture("", ThemeMode.DARK, InUse)
}
