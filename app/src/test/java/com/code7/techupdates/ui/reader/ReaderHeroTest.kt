package com.code7.techupdates.ui.reader

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.size.Dimension
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_continue_note
import com.code7.techupdates.ui.components.HeroImages
import com.code7.techupdates.ui.components.LocalHeroImages
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.library.FakeLibrarySource
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.FakeHeroImages
import com.code7.techupdates.uitest.HeroPictures
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitNode
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.CompletableDeferred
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
class ReaderHeroTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val lookup = FakeStoryLookup()
    private val library = FakeLibrarySource()
    private val articles = FakeArticles()
    private val heroes = FakeHeroImages(found = HeroPictures.URL)
    private var provided: HeroImages? by mutableStateOf(HeroImages(heroes, allowed = true))
    private var clock = 5_000_000L
    private val body = "The quick brown fox explains the new compiler. ".repeat(10).trim()
    private val paragraphs = List(14) { "Paragraph $it. $body" }.joinToString("\n\n")

    private fun launch(markdown: String = body) {
        lookup.remember(story("1", "A new compiler"))
        articles.result = Result.success(markdown)
        val viewModel = ReaderViewModel("1", lookup, library, articles, FakeLearner(), nowMillis = { clock })
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalHeroImages provides provided) {
                    ReaderRoute(ReaderNavigation(onBack = {}, onOpenComments = {}), viewModel)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun awaitHero() = compose.awaitNode(hasTestTag(HERO))

    private fun heroCount() = compose.onAllNodesWithTag(HERO)

    /** Where the article column starts: right under the top bar (67 dp on this device). */
    private val columnTop = 67.dp

    /** Without a picture the headline sits where it always did: below the column's 18 dp padding. */
    private fun assertPageUnchanged() {
        heroCount().assertCountEquals(0)
        assertEquals(columnTop + 18.dp, compose.onNodeWithText("A new compiler").getBoundsInRoot().top)
    }

    @Test
    fun foundPicture_runsEdgeToEdgeAboveTheTitle() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        launch()
        awaitHero()
        val hero = compose.onNodeWithTag(HERO).getBoundsInRoot()
        assertEquals(0.dp, hero.left)
        assertEquals(393.dp, hero.width)
        // 1200x630 across 393 dp, at two pixels per dp.
        assertEquals(206.5.dp, hero.height)
        assertEquals(columnTop, hero.top)
        assertEquals(hero.bottom + 16.dp, compose.onNodeWithText("A new compiler").getBoundsInRoot().top)
    }

    @Test
    fun foundPicture_isDecodedAtDisplaySize() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture(width = 4000, height = 3000))
        launch()
        awaitHero()
        // xhdpi: two pixels per dp.
        val size = HeroPictures.requests.first { it.first == HeroPictures.URL }.second
        assertEquals(Dimension(786), size.width)
        assertEquals(Dimension(413), size.height)
    }

    @Test
    fun foundPicture_isDecorative() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        launch()
        awaitHero()
        compose
            .onNodeWithTag(HERO)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Focused))
    }

    @Test
    fun noPicture_leavesThePageAsItWas() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        heroes.found = null
        launch()
        compose.awaitText("The quick brown fox", substring = true)
        compose.awaitCondition { heroes.finds.isNotEmpty() }
        compose.waitForIdle()
        assertPageUnchanged()
    }

    @Test
    fun withoutTheLocal_leavesThePageAsItWas() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        provided = null
        launch()
        compose.awaitText("The quick brown fox", substring = true)
        assertPageUnchanged()
        assertTrue(heroes.finds.isEmpty())
    }

    @Test
    fun imagesNotAllowed_leavesThePageAsItWas() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        provided = HeroImages(heroes, allowed = false)
        launch()
        compose.awaitText("The quick brown fox", substring = true)
        assertPageUnchanged()
        assertTrue(heroes.finds.isEmpty())
    }

    @Test
    fun loadError_leavesThePageAsItWas() {
        HeroPictures.install()
        launch()
        compose.awaitText("The quick brown fox", substring = true)
        compose.awaitCondition { HeroPictures.requests.any { it.first == HeroPictures.URL } }
        compose.waitForIdle()
        assertPageUnchanged()
    }

    @Test
    fun tooNarrowPicture_countsAsNone() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture(width = 199, height = 400))
        launch()
        compose.awaitCondition { HeroPictures.requests.any { it.first == HeroPictures.URL } }
        compose.waitForIdle()
        assertPageUnchanged()
    }

    @Test
    fun tooLowPicture_countsAsNone() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture(width = 800, height = 99))
        launch()
        compose.awaitCondition { HeroPictures.requests.any { it.first == HeroPictures.URL } }
        compose.waitForIdle()
        assertPageUnchanged()
    }

    @Test
    fun smallestAcceptedPicture_isShown() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture(width = 200, height = 100))
        launch()
        awaitHero()
    }

    @Test
    fun pictureReadyAfterScrollingAway_isNotInserted() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        heroes.gate = CompletableDeferred()
        launch(paragraphs)
        compose.awaitText("Paragraph 13.", substring = true)
        compose.onNodeWithText("Paragraph 6.", substring = true).performScrollTo()
        val before = compose.onNodeWithText("Paragraph 6.", substring = true).getBoundsInRoot().top

        heroes.gate?.complete(Unit)
        compose.awaitCondition { HeroPictures.requests.any { it.first == HeroPictures.URL } }
        compose.waitForIdle()
        heroCount().assertCountEquals(0)
        assertEquals(before, compose.onNodeWithText("Paragraph 6.", substring = true).getBoundsInRoot().top)
    }

    @Test
    fun pictureReadyAtTheTop_isInsertedWhileTheTextIsStillShort() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        heroes.gate = CompletableDeferred()
        launch(paragraphs)
        compose.awaitText("Paragraph 13.", substring = true)
        heroes.gate?.complete(Unit)
        awaitHero()
    }

    @Test
    fun articleStartingWithTheSamePicture_showsItOnce() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        // The article text arrives once the picture is up: the first image is never drawn.
        articles.gate = CompletableDeferred()
        launch("![](http://img.example/hero.jpg?width=1200#x)\n\n$body")
        awaitHero()
        articles.gate?.complete(Unit)
        compose.awaitText("The quick brown fox", substring = true)
        compose.waitForIdle()
        assertTrue(HeroPictures.requests.none { it.first.contains("width=1200") })
    }

    @Test
    fun articleStartingWithTheSamePicture_keepsItWhenThereIsNoHero() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        provided = null
        launch("![](https://img.example/hero.jpg?width=1200)\n\n$body")
        compose.awaitText("The quick brown fox", substring = true)
        compose.awaitCondition { HeroPictures.requests.any { it.first.contains("width=1200") } }
    }

    @Test
    fun otherArticleImages_stayWhenTheHeroShows() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        articles.gate = CompletableDeferred()
        launch("![](https://img.example/hero.jpg)\n\n$body\n\n![](https://img.example/other.jpg)")
        awaitHero()
        articles.gate?.complete(Unit)
        compose.awaitCondition { HeroPictures.requests.any { it.first.endsWith("other.jpg") } }
    }

    @Test
    fun reachingTheEnd_stillMarksTheStoryRead() {
        HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
        launch(paragraphs)
        awaitHero()
        compose.awaitText("Paragraph 13.", substring = true)
        // Past the minimum reading time, so reaching the end counts.
        clock += 60 * 60 * 1000L
        val note = compose.onNodeWithText(string(Res.string.reader_continue_note))
        note.performScrollTo().assertIsDisplayed()
        // Scrolling to the note leaves it under the dock; a fling (which never pulls) takes it clear.
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = top, durationMillis = 80) }
        compose.waitForIdle()
        compose.awaitCondition { library.readHows.isNotEmpty() }
        assertEquals(listOf("1" to ReadHow.AUTO), library.readHows)
    }

    private companion object {
        const val HERO = "reader-hero"
    }
}
