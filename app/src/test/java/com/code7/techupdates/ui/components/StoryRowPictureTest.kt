package com.code7.techupdates.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.size.Dimension
import com.code7.techupdates.data.HeroImageLookup
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.opensInReader
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_comments
import com.code7.techupdates.resources.card_read_later
import com.code7.techupdates.resources.card_remove_later
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.feed.tagRes
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.LocalDensityMode
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.FakeHeroImages
import com.code7.techupdates.uitest.HeroPictures
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.plural
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import androidx.compose.ui.unit.Density as UnitDensity

/** The picture in Comfortable story rows and the bookmark's new place (task 2109). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRowPictureTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val heroes = FakeHeroImages(found = HeroPictures.URL)
    private var provided: HeroImages? by mutableStateOf(HeroImages(heroes, allowed = true))
    private val base = PreviewData.cards[0].copy(isSaved = false)
    private val rowId = "row"
    private val longTitle = "A headline that is far too long to fit on just one line of a phone-sized story row"

    private fun row(
        card: StoryCardUi = base,
        id: String = rowId,
        title: AnnotatedString = AnnotatedString(card.story.title),
    ) = @Composable {
        StoryRow(
            card = card,
            nowEpochSec = PreviewData.NOW,
            onOpen = { events += "open" },
            onOpenComments = { events += "comments" },
            onToggleLater = { events += "later" },
            title = title,
            testId = id,
        )
    }

    private fun show(
        density: Density = Density.COMFORTABLE,
        fontScale: Float = 1f,
        width: Int? = null,
        content: @Composable () -> Unit = row(),
    ) = compose.setContent {
        Code7Theme(darkTheme = false) {
            CompositionLocalProvider(
                LocalDensityMode provides density,
                LocalHeroImages provides provided,
                LocalDensity provides UnitDensity(LocalDensity.current.density, fontScale),
            ) {
                Box(if (width != null) Modifier.width(width.dp) else Modifier) { content() }
            }
        }
    }

    private fun image(id: String = rowId) = compose.onNodeWithTag("$id-image", useUnmergedTree = true)

    private fun imageCount(id: String = rowId) = compose.onAllNodesWithTag("$id-image", useUnmergedTree = true)

    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot()

    private fun awaitPicture(id: String = rowId) =
        compose.awaitCondition { imageCount(id).fetchSemanticsNodes().isNotEmpty() }

    private fun awaitLookup() = compose.awaitCondition { heroes.finds.isNotEmpty() }

    private fun title() = bounds(base.story.title)

    /** Waits until the lookup and the download are over, for rows that end up without a picture. */
    private fun settle() {
        awaitLookup()
        compose.awaitCondition { HeroPictures.requests.any { it.first == HeroPictures.URL } }
        compose.waitForIdle()
    }

    @Test
    fun picture_is76By54_atTheRight_12DpFromTheText() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show()
        awaitPicture()
        val picture = image().getBoundsInRoot()
        assertEquals(76.dp, picture.width)
        assertEquals(54.dp, picture.height)
        assertEquals(393.dp - 16.dp, picture.right)
        assertTrue(title().right <= picture.left - 12.dp)
        // Level with the top of the row's content, above the title.
        assertEquals(compose.onNodeWithTag(rowId).getBoundsInRoot().top + 11.dp, picture.top)
        assertTrue(picture.top < title().top)
    }

    @Test
    fun feedStory_hasNoPictureLookup() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        val site = base.story.copy(id = "f:verge:1", sourceId = "verge")
        show(content = row(base.copy(story = site, opensInReader = site.opensInReader(null))))
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        assertTrue(heroes.finds.isEmpty())
    }

    @Test
    fun readableFeedStory_hasItsPicture() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        val site = base.story.copy(id = "f:lobsters:1", sourceId = "lobsters")
        show(content = row(base.copy(story = site, opensInReader = site.opensInReader(null))))
        awaitPicture()
        assertEquals(listOf(site.url), heroes.finds)
    }

    @Test
    fun picture_isDecodedAtItsDisplaySize() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture(width = 4000, height = 3000))
        show()
        awaitPicture()
        val size = HeroPictures.requests.first { it.first == HeroPictures.URL }.second
        // xhdpi, two pixels per dp: 152x108, raised to 200 wide so that a normal photo, which the usable-size
        // check sees as decoded, does not count as too small.
        assertEquals(Dimension(200), size.width)
        assertEquals(Dimension(108), size.height)
    }

    @Test
    fun picture_isDecorative_andTappingItOpensTheStory() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show()
        awaitPicture()
        image()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Focused))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
        image().performClick()
        assertEquals(listOf("open"), events)
        // The row's merged description is the same with and without it.
        val description = "${base.story.title} · ${base.domain} · 512 points · 230 comments"
        compose
            .onNode(
                androidx.compose.ui.test
                    .hasContentDescription(description),
            ).assertIsDisplayed()
    }

    @Test
    fun lookupRunning_keepsTheSpaceFree_thenTheTitleDoesNotMove() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        val gate = CompletableDeferred<Unit>()
        heroes.gate = gate
        show(content = row(title = AnnotatedString(longTitle)))
        awaitLookup()
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        val before = bounds(longTitle)
        assertTrue(before.right <= 393.dp - 16.dp - 76.dp - 12.dp)
        gate.complete(Unit)
        awaitPicture()
        assertEquals(before, bounds(longTitle))
    }

    @Test
    fun noPictureFound_usesTheFullWidth() {
        heroes.found = null
        HeroPictures.install()
        show(content = row(title = AnnotatedString(longTitle)))
        awaitLookup()
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        assertTrue(bounds(longTitle).right > 393.dp - 16.dp - 76.dp)
    }

    @Test
    fun downloadFails_usesTheFullWidth() {
        HeroPictures.install()
        show(content = row(title = AnnotatedString(longTitle)))
        settle()
        imageCount().assertCountEquals(0)
        assertTrue(bounds(longTitle).right > 393.dp - 16.dp - 76.dp)
    }

    @Test
    fun smallPicture_usesTheFullWidth() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture(width = 199, height = 400))
        show(content = row(title = AnnotatedString(longTitle)))
        settle()
        imageCount().assertCountEquals(0)
        assertTrue(bounds(longTitle).right > 393.dp - 16.dp - 76.dp)
    }

    @Test
    fun smallestAcceptedPicture_isShown() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture(width = 200, height = 100))
        show()
        awaitPicture()
    }

    @Test
    fun imagesNotAllowed_fullWidthAtOnce_andNoLookup() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        provided = HeroImages(heroes, allowed = false)
        show(content = row(title = AnnotatedString(longTitle)))
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        assertTrue(bounds(longTitle).right > 393.dp - 16.dp - 76.dp)
        assertTrue(heroes.finds.isEmpty() && heroes.cachedCalls.isEmpty())
    }

    @Test
    fun withoutTheLocal_fullWidthAtOnce_andNoLookup() {
        provided = null
        show(content = row(title = AnnotatedString(longTitle)))
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        assertTrue(bounds(longTitle).right > 393.dp - 16.dp - 76.dp)
        assertTrue(heroes.finds.isEmpty() && heroes.cachedCalls.isEmpty())
    }

    @Test
    fun selfPost_isNeverLookedUp() {
        val selfPost = base.copy(story = base.story.copy(url = null))
        show(content = row(selfPost))
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        assertTrue(heroes.finds.isEmpty() && heroes.cachedCalls.isEmpty())
    }

    @Test
    fun compact_doesNoLookup_andKeepsTheBookmarkWhereItWas() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show(density = Density.COMPACT)
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        assertTrue(heroes.finds.isEmpty() && heroes.cachedCalls.isEmpty())
        val bookmark = compose.onNodeWithTag("$rowId-save").getBoundsInRoot()
        assertEquals(48.dp, bookmark.width)
        assertEquals(393.dp, bookmark.right)
    }

    @Test
    fun largeFont_dropsThePicture_andDoesNoLookup() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show(fontScale = 1.5f)
        compose.waitForIdle()
        imageCount().assertCountEquals(0)
        assertTrue(heroes.finds.isEmpty() && heroes.cachedCalls.isEmpty())
    }

    @Test
    fun justBelowTheLargeFont_stillShowsThePicture() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show(fontScale = 1.4f)
        awaitPicture()
    }

    @Test
    fun fontScaleTwo_andNarrowWidth_keepEverythingReachable() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show(fontScale = 2f, width = 320, content = row(base.copy(why = listOf("rust", "compilers"))))
        compose.waitForIdle()
        compose.onNodeWithText(base.story.title, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("$rowId-save").assertIsDisplayed()
        compose.onNodeWithTag("$rowId-comments").assertIsDisplayed()
    }

    @Test
    fun narrowWidth_keepsThePictureAndTheMetaLineApart() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show(width = 320, content = row(base.copy(why = listOf("rust", "compilers"))))
        awaitPicture()
        val picture = image().getBoundsInRoot()
        assertEquals(320.dp - 16.dp, picture.right)
        val comments = compose.onNodeWithTag("$rowId-comments").getBoundsInRoot()
        val bookmark = compose.onNodeWithTag("$rowId-save").getBoundsInRoot()
        assertTrue(comments.right <= bookmark.left)
    }

    @Test
    fun highlightedTitleAndWhyLine_stillShow() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        val highlighted =
            buildAnnotatedString {
                withStyle(SpanStyle(background = androidx.compose.ui.graphics.Color.Yellow)) { append("Anthropic") }
                append(" releases a new Claude model")
            }
        show(content = row(base.copy(why = listOf("rust", "compilers")), title = highlighted))
        awaitPicture()
        compose.onNodeWithText("rust", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Anthropic releases", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun topicTag_followsTheDomain_inComfortable() {
        show()
        val domain = bounds(base.domain)
        val tag = bounds(string(base.topic!!.builtIn!!.tagRes))
        assertTrue(tag.left - domain.right < 20.dp)
    }

    // The bookmark.

    @Test
    fun bookmark_isAtTheEndOfTheMetaLine_withAFullTouchTarget() {
        show()
        val bookmark = compose.onNodeWithTag("$rowId-save")
        bookmark.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        val box = bookmark.getBoundsInRoot()
        val row = compose.onNodeWithTag(rowId).getBoundsInRoot()
        val comments = compose.onNodeWithTag("$rowId-comments").getBoundsInRoot()
        val points = compose.onNodeWithText("▲ 512", substring = true, useUnmergedTree = true).getBoundsInRoot()
        assertTrue("inside the row", box.bottom <= row.bottom && box.right <= row.right)
        assertTrue("clear of comments", !overlaps(box, comments))
        assertTrue("right of comments", box.left >= comments.right)
        // The icon sits on the line of the numbers.
        val icon = compose.onNodeWithContentDescription(string(Res.string.card_read_later), useUnmergedTree = true)
        val iconCentre = icon.getBoundsInRoot().let { it.top + it.height / 2 }
        assertTrue(abs((points.top + points.height / 2 - iconCentre).value) <= 1f)
    }

    @Test
    fun bookmark_doesNotMakeTheRowTaller() {
        show()
        val row = compose.onNodeWithTag(rowId).getBoundsInRoot()
        val points = compose.onNodeWithText("▲ 512", substring = true, useUnmergedTree = true).getBoundsInRoot()
        // The row ends 11 dp below the metadata text: nothing taller than the text is in that line.
        assertEquals(11.dp, row.bottom - points.bottom)
    }

    @Test
    fun bookmark_neverReachesTheNextRowsTargets() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        show(
            content = {
                Column {
                    row(base, "a")()
                    row(base.copy(story = base.story.copy(id = "3", url = "https://b.example/")), "b")()
                }
            },
        )
        val firstSave = compose.onNodeWithTag("a-save").getBoundsInRoot()
        val secondTop = compose.onNodeWithTag("b").getBoundsInRoot().top
        val secondComments = compose.onNodeWithTag("b-comments").getBoundsInRoot()
        val secondSave = compose.onNodeWithTag("b-save").getBoundsInRoot()
        assertTrue(firstSave.bottom <= secondTop)
        assertTrue(!overlaps(firstSave, secondComments) && !overlaps(firstSave, secondSave))
    }

    @Test
    fun bookmark_togglesWithoutOpening_andKeepsItsDescriptions() {
        show()
        compose
            .onNodeWithTag("$rowId-save")
            .assertIsOff()
            .performClick()
        assertEquals(listOf("later"), events)
        compose.onNodeWithContentDescription(string(Res.string.card_read_later), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("$rowId-comments").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDescription,
                listOf(plural(Res.plurals.card_comments, 230)),
            ),
        )
    }

    @Test
    fun savedBookmark_isOn_withItsOwnDescription() {
        show(content = row(base.copy(isSaved = true)))
        compose.onNodeWithTag("$rowId-save").assertIsOn()
        compose
            .onNodeWithContentDescription(
                string(Res.string.card_remove_later),
                useUnmergedTree = true,
            ).assertExists()
    }

    // Lists.

    private val lazyUrls = List(40) { "https://site$it.example/" }
    private lateinit var listState: LazyListState

    private fun showList() {
        heroes.answers += lazyUrls.associateWith { it }
        HeroPictures.install(*lazyUrls.map { it to HeroPictures.picture() }.toTypedArray())
        show(
            content = {
                listState = rememberLazyListState()
                LazyColumn(Modifier.width(393.dp), state = listState) {
                    itemsIndexed(lazyUrls) { index, url ->
                        row(base.copy(story = base.story.copy(id = "id$index", url = url)), "r$index")()
                    }
                }
            },
        )
    }

    @Test
    fun lookups_onlyForComposedRows_andScrollingAwayCancelsThem() {
        heroes.gate = CompletableDeferred()
        showList()
        compose.awaitCondition { heroes.finds.isNotEmpty() }
        compose.waitForIdle()
        val composed = heroes.finds.toSet()
        assertTrue(composed.size < lazyUrls.size)
        assertFalse(lazyUrls.last() in composed)
        compose.onNodeWithTag("r0").assertIsDisplayed()
        scrollTo(lazyUrls.lastIndex)
        compose.awaitCondition { heroes.cancelled > 0 }
        assertTrue(lazyUrls.last() in heroes.finds)
    }

    @Test
    fun scrollingBack_showsARememberedPictureAtOnce() {
        showList()
        awaitPicture("r0")
        scrollTo(lazyUrls.lastIndex)
        compose.waitForIdle()
        imageCount("r0").assertCountEquals(0)
        // Remembered now: the lookup would hang, and the picture still has to be there.
        heroes.gate = CompletableDeferred()
        heroes.cachedAnswer = HeroImageLookup.Found(lazyUrls[0])
        scrollTo(0)
        compose.waitForIdle()
        image("r0").assertIsDisplayed()
    }

    private fun overlaps(
        a: DpRect,
        b: DpRect,
    ) = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    private fun scrollTo(index: Int) {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(index)
    }
}
