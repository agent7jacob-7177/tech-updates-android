package com.code7.techupdates.ui.reader

import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.local.SwipeHintSettings
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_next_article
import com.code7.techupdates.resources.reader_previous_article
import com.code7.techupdates.resources.reader_saved_later
import com.code7.techupdates.resources.reader_undo
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.library.FakeLibrarySource
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.performCustomAction
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Swiping between articles (docs/SOUNDS_AND_SWIPE.md, section 2): the gestures, what they record, and what stays. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReaderPagerTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val lookup = FakeStoryLookup()
    private val library = FakeLibrarySource()
    private val learner = FakeLearner()
    private val articles = FakeArticles()
    private val loadedAhead = mutableListOf<String>()
    private var now = 5_000_000L

    private val closes = mutableListOf<ReadReceipt?>()
    private val comments = mutableListOf<String>()

    /** What the reader told the shell and will tell the sounds: every settled article, in order. */
    private val settled = mutableListOf<String>()

    private val hints =
        object : SwipeHintSettings {
            override val swipeHintSeen = MutableStateFlow(true)

            override suspend fun setSwipeHintSeen() {
                swipeHintSeen.value = true
            }
        }

    /** The back stack entry's view models; another one is a new process. */
    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private var owner by mutableStateOf(Owner())

    private val models =
        ReaderModels(
            page = { id ->
                viewModelFactory {
                    initializer { ReaderViewModel(id, lookup, library, articles, learner, nowMillis = { now }) }
                }
            },
            pages = { order, opened ->
                viewModelFactory {
                    initializer {
                        val ahead =
                            LoadAhead(order, opened, MutableStateFlow(true)) { id ->
                                loadedAhead += id
                                articles.cache[url(id)] = text(id)
                                Result.success(Unit)
                            }
                        ReaderPagesViewModel(order, opened, ahead, hints)
                    }
                }
            },
        )

    private fun url(id: String) = "https://www.example.com/$id"

    private fun text(id: String) = "Text of article $id."

    private fun title(id: String) = "Title $id"

    private fun paragraphs(id: String) =
        List(12) { "Paragraph $it of $id. " + "The quick brown fox explains the compiler. ".repeat(6) }
            .joinToString("\n\n")

    /** Stories "1" to "4", all cached unless a test says otherwise. */
    private fun launch(
        opened: String = "2",
        order: List<String> = listOf("1", "2", "3", "4"),
        cached: Set<String> = order.toSet(),
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        texts: Map<String, String> = emptyMap(),
    ): StateRestorationTester {
        order.forEach { lookup.remember(story(it, title(it))) }
        cached.forEach { articles.cache[url(it)] = texts[it] ?: text(it) }
        articles.result = Result.success("Fetched text.")
        val navigation =
            ReaderNavigation(
                onBack = { closes += null },
                onOpenComments = { comments += it },
                onClose = { closes += it },
                onArticle = { settled += it },
            )
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalLayoutDirection provides layoutDirection,
            ) {
                Code7Theme(dynamicColor = false) { ReaderRoute(opened, order, navigation, models) }
            }
        }
        compose.awaitText(title(opened))
        compose.waitForIdle()
        return restoration
    }

    private fun opens() = learner.recorded.filter { it.first == SignalKind.OPEN }.map { it.second }

    /** A deliberate sideways drag over [fraction] of the width; negative is to the left. */
    private fun drag(
        fraction: Float,
        tag: String = "reader-pager",
        millis: Long = 300,
    ) {
        compose.onNodeWithTag(tag).performTouchInput {
            swipe(center, Offset(centerX + width * fraction, centerY), durationMillis = millis)
        }
        compose.waitForIdle()
    }

    private fun next() = drag(-0.45f)

    private fun previous() = drag(0.45f)

    private fun assertArticle(id: String) {
        compose.onNodeWithText(title(id)).assertIsDisplayed()
        compose.onAllNodesWithTag("reader-content").assertCountEquals(1)
        compose.onNodeWithTag("reader-content").assertIsDisplayed()
    }

    // ---- swiping

    @Test
    fun swipes_goThroughTheOrder_andOpenEachSettledArticleOnce() {
        launch()
        assertArticle("2")
        next()
        assertArticle("3")
        previous()
        assertArticle("2")
        previous()
        assertArticle("1")
        assertEquals(listOf("2", "3", "2", "1"), settled)
        assertEquals(listOf("2", "3", "1"), opens())
        assertEquals(emptyList<String>(), articles.requests)
        assertEquals(emptyList<Pair<String, ReadHow>>(), library.readHows)
    }

    @Test
    fun rightToLeft_mirrorsTheSwipes() {
        launch(layoutDirection = LayoutDirection.Rtl)
        drag(0.45f)
        assertArticle("3")
        drag(-0.45f)
        drag(-0.45f)
        assertArticle("1")
        assertEquals(listOf("2", "3", "2", "1"), settled)
    }

    @Test
    fun firstAndLastArticle_springBack() {
        launch(opened = "1", order = listOf("1", "2"))
        previous()
        assertArticle("1")
        next()
        next()
        assertArticle("2")
        assertEquals(listOf("1", "2"), settled)
        assertEquals(listOf("1", "2"), opens())
    }

    @Test
    fun aPageOnlyDraggedIn_showsItsHeader_andOpensOrFetchesNothing() {
        launch(cached = setOf("2"))
        compose.onNodeWithTag("reader-pager").performTouchInput {
            down(center)
            moveBy(Offset(-viewConfiguration.touchSlop - 1f, 0f))
            repeat(6) { moveBy(Offset(-width * 0.05f, 0f)) }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title("3")).assertExists()
        // The bars and the tags stay with the article that is still the settled one.
        compose.onAllNodesWithTag("reader-content").assertCountEquals(1)
        compose.onAllNodesWithTag("reader-share").assertCountEquals(1)
        assertEquals(listOf("2"), opens())
        assertEquals(emptyList<String>(), articles.requests)

        // Back to where it was, and slowly: no fling.
        compose.onNodeWithTag("reader-pager").performTouchInput {
            repeat(6) { moveBy(Offset(width * 0.05f, 0f), delayMillis = 100) }
            up()
        }
        compose.waitForIdle()
        assertArticle("2")
        assertEquals(listOf("2"), settled)
        assertEquals(listOf("2"), opens())
        assertEquals(emptyList<String>(), articles.requests)
    }

    @Test
    fun aPassedArticle_isNotOpened() {
        launch(opened = "1")
        compose.mainClock.autoAdvance = false
        val pager = compose.onNodeWithTag("reader-pager")
        pager.performTouchInput { swipe(center, Offset(centerX - width * 0.45f, centerY), durationMillis = 60) }
        // Still sliding when the next swipe starts.
        compose.mainClock.advanceTimeBy(80)
        assertEquals(listOf("1"), settled)
        pager.performTouchInput { swipe(center, Offset(centerX - width * 0.45f, centerY), durationMillis = 60) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertArticle("3")
        assertEquals(listOf("1", "3"), settled)
        assertEquals(listOf("1", "3"), opens())
    }

    @Test
    fun textThatIsNotCached_isFetchedOnSettling() {
        launch(cached = setOf("2"))
        next()
        compose.awaitText("Fetched text.")
        assertEquals(listOf(url("3")), articles.requests)
    }

    @Test
    fun theDock_staysInItsPlace_whileTheArticleChanges() {
        launch()
        val dock = compose.onNodeWithTag("reader-share")
        val place = dock.getBoundsInRoot()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("reader-pager").performTouchInput {
            swipe(center, Offset(centerX - width * 0.45f, centerY), durationMillis = 100)
        }
        repeat(60) {
            compose.mainClock.advanceTimeByFrame()
            assertEquals(place, dock.getBoundsInRoot())
        }
        assertArticle("3")
    }

    @Test
    fun oneStory_orAStoryOutsideTheOrder_isAReaderWithoutPages() {
        launch(opened = "2", order = listOf("2"))
        compose.onAllNodesWithTag("reader-pager").assertCountEquals(0)
        assertEquals(listOf("2"), opens())
        assertEquals(listOf("2"), settled)
    }

    // ---- sideways or vertical

    @Test
    fun aVerticalDrag_doesNotPage_evenWhenItTurnsSideways() {
        launch(texts = mapOf("2" to paragraphs("2")))
        compose.awaitText("Paragraph 1 of 2.", substring = true)
        compose.onNodeWithTag("reader-pager").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, -30f)) }
            repeat(10) { moveBy(Offset(-width * 0.05f, 0f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("2"), settled)
    }

    @Test
    fun aSidewaysDrag_doesNotPull_evenWhenItTurnsVertical() {
        launch()
        compose.awaitText(text("2"))
        for (down in listOf(1f, -1f)) {
            compose.onNodeWithTag("reader-pager").performTouchInput {
                down(center)
                repeat(4) { moveBy(Offset(-20f, 0f)) }
                repeat(10) { moveBy(Offset(0f, down * height * 0.04f)) }
                repeat(4) { moveBy(Offset(20f, 0f), delayMillis = 100) }
                up()
            }
            compose.waitForIdle()
        }
        assertEquals(emptyList<ReadReceipt?>(), closes)
        assertEquals(emptyList<Pair<String, ReadHow>>(), library.readHows)
    }

    @Test
    fun bothPulls_workOnAPageThatWasSwipedTo() {
        launch()
        next()
        compose.awaitText(text("3"))
        pull(down = true)
        assertEquals(listOf<ReadReceipt?>(null), closes)
        assertEquals(emptyList<Pair<String, ReadHow>>(), library.readHows)

        pull(down = false)
        compose.awaitCondition { closes.size == 2 }
        assertEquals("3", closes.last()?.story?.id)
        assertEquals(listOf("3" to ReadHow.AUTO), library.readHows)
        assertEquals(listOf("2", "3"), settled)
    }

    private fun pull(down: Boolean) {
        compose.onNodeWithTag("reader-pager").performTouchInput {
            val far = height * if (down) 0.45f else -0.45f
            swipe(center, Offset(centerX, centerY + far), durationMillis = 1_500)
        }
        compose.waitForIdle()
    }

    private val longLine = "val answer = " + "compute(everything) + ".repeat(8)

    /** Drags left at the height of [node], over most of the page, to the end of what scrolls there and past it. */
    private fun dragLeftOn(node: SemanticsMatcher) {
        val y =
            compose
                .onNode(node)
                .fetchSemanticsNode()
                .boundsInRoot.center.y
        repeat(8) {
            compose.onRoot().performTouchInput {
                swipe(Offset(width * 0.9f, y), Offset(width * 0.1f, y), durationMillis = 120)
            }
            compose.waitForIdle()
        }
    }

    @Test
    fun aCodeBlock_scrollsOnlyItself_alsoAtItsEnd() {
        launch(texts = mapOf("2" to "```\n$longLine\n```\n\nAfter the code."))
        compose.awaitText("After the code.")
        dragLeftOn(hasText("val answer", substring = true))
        assertEquals(listOf("2"), settled)
        // Next to it the page turns as everywhere.
        next()
        assertEquals(listOf("2", "3"), settled)
    }

    @Test
    fun aCodeBlockOfASelfPost_andAShortOne_keepTheirDrags() {
        val post = story("2", title("2"), url = null, storyText = "<p>Try</p><pre><code>x = 1</code></pre>")
        launch(cached = setOf("1", "3"))
        assertEquals(listOf("2"), settled)
        owner = Owner()
        lookup.remember(post)
        compose.awaitText("x = 1")
        settled.clear()
        dragLeftOn(hasText("x = 1"))
        assertEquals(emptyList<String>(), settled)
    }

    @Test
    fun aWideTable_scrollsOnlyItself_alsoAtItsEnd() {
        val columns = 1..8
        val table =
            columns.joinToString("|", "|", "|") { "Head $it" } + "\n" + columns.joinToString("|", "|", "|") { "---" } +
                "\n" + columns.joinToString("|", "|", "|") { "Cell $it" }
        launch(texts = mapOf("2" to "$table\n\nAfter the table."))
        compose.awaitText("After the table.")
        dragLeftOn(hasText("Cell 1"))
        assertEquals(listOf("2"), settled)
    }

    // ---- marking read

    @Test
    fun swipingPast_marksNothingRead_andTheClockStartsWithSettling() {
        // All four are short: their ends are on screen from the start.
        launch()
        now += LONG_ENOUGH
        next()
        next()
        assertEquals(emptyList<Pair<String, ReadHow>>(), library.readHows)
        previous()
        assertEquals(emptyList<Pair<String, ReadHow>>(), library.readHows)
    }

    @Test
    fun onlyTheSettledArticle_isMarkedReadAtItsEnd() {
        launch(texts = mapOf("3" to paragraphs("3")))
        next()
        compose.awaitText("Paragraph 11 of 3.", substring = true)
        now += LONG_ENOUGH
        compose.onNodeWithTag("reader-content").performTouchInput {
            repeat(12) { swipe(Offset(centerX, height * 0.7f), Offset(centerX, height * 0.2f), durationMillis = 100) }
        }
        compose.awaitCondition { library.readHows.isNotEmpty() }
        assertEquals(listOf("3" to ReadHow.AUTO), library.readHows)
        assertEquals(emptyList<ReadReceipt?>(), closes)
    }

    // ---- what stays with an article

    @Test
    fun theBars_belongToTheSettledArticle() {
        launch()
        next()
        compose.onNodeWithTag("reader-comments").performClick()
        assertEquals(listOf("3"), comments)
        compose.onNodeWithTag("reader-save").performClick()
        compose.awaitCondition { library.later.value.isNotEmpty() }
        assertEquals(listOf("3"), library.later.value.map { it.story.id })
    }

    @Test
    fun undo_actsOnItsStory_afterASwipe() {
        launch()
        library.save(story("3", title("3")))
        compose.onNodeWithTag("reader-save").performClick()
        compose.awaitText(string(Res.string.reader_saved_later))
        assertEquals(
            setOf("2", "3"),
            library.later.value
                .map { it.story.id }
                .toSet(),
        )
        next()
        assertArticle("3")
        compose.onNodeWithText(string(Res.string.reader_undo)).performClick()
        compose.awaitCondition { library.later.value.size == 1 }
        assertEquals(listOf("3"), library.later.value.map { it.story.id })
    }

    @Test
    fun eachPage_keepsItsScrollPosition() {
        launch(texts = mapOf("2" to paragraphs("2"), "3" to paragraphs("3")))
        compose.awaitText("Paragraph 8 of 2.", substring = true)
        compose.onNodeWithText("Paragraph 8 of 2.", substring = true).performScrollTo().assertIsDisplayed()
        next()
        compose.awaitText("Paragraph 0 of 3.", substring = true)
        compose.onNodeWithText(title("3")).assertIsDisplayed()
        next()
        previous()
        previous()
        compose.awaitText("Paragraph 8 of 2.", substring = true)
        compose.onNodeWithText("Paragraph 8 of 2.", substring = true).assertIsDisplayed()
    }

    // ---- rotation and process restore

    @Test
    fun rotation_keepsThePageAndRecordsNothingAgain() {
        val restoration = launch(texts = mapOf("3" to paragraphs("3")))
        next()
        compose.awaitText("Paragraph 8 of 3.", substring = true)
        compose.onNodeWithText("Paragraph 8 of 3.", substring = true).performScrollTo()
        // The view models stay, the composition is built again.
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitText("Paragraph 8 of 3.", substring = true)
        compose.waitForIdle()
        compose.onNodeWithText("Paragraph 8 of 3.", substring = true).assertIsDisplayed()
        assertEquals(listOf("2", "3"), opens())
        assertEquals("3", settled.last())
    }

    @Test
    fun processRestore_keepsTheOrderAndThePage() {
        val restoration = launch()
        next()
        owner = Owner()
        settled.clear()
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitText(title("3"))
        compose.waitForIdle()
        assertArticle("3")
        next()
        previous()
        previous()
        assertArticle("2")
        assertEquals(setOf("3"), settled.takeWhile { it == "3" }.toSet())
        assertEquals(listOf("4", "3", "2"), settled.dropWhile { it == "3" })
    }

    // ---- loading ahead

    @Test
    fun theNextText_isLoadedAheadOfTheSwipe_andShownWhenItIsDraggedIn() {
        launch(cached = setOf("2"))
        // Seen while it had no text yet, and left again.
        compose.onNodeWithTag("reader-pager").performTouchInput {
            down(center)
            moveBy(Offset(-viewConfiguration.touchSlop - 60f, 0f))
            moveBy(Offset(60f, 0f), delayMillis = 200)
            up()
        }
        assertEquals(emptyList<String>(), loadedAhead)
        shadowIdle(2_100)
        assertEquals(listOf("3"), loadedAhead)
        next()
        compose.awaitText(text("3"))
        assertEquals(emptyList<String>(), articles.requests)
    }

    @Test
    fun loadingAhead_endsWithTooManyRequests() {
        launch(opened = "1", order = listOf("1", "2", "3"), cached = setOf("1", "3"))
        shadowIdle(2_100)
        assertEquals(listOf("2"), loadedAhead)
        articles.cache.remove(url("2"))
        articles.result = Result.failure(ReaderException(ReaderFailure.RATE_LIMITED, status = 429))
        next()
        shadowIdle(2_100)
        assertEquals(listOf(url("2")), articles.requests)
        // Not from the refused page, and not from one with a text either: the service is left alone from here on.
        previous()
        shadowIdle(2_100)
        assertEquals(listOf("2"), loadedAhead)
    }

    @Test
    fun loadingAhead_waitsForTheText() {
        launch(opened = "1", order = listOf("1", "2", "3"), cached = setOf("1"))
        articles.result = Result.failure(ReaderException(ReaderFailure.NETWORK))
        next()
        shadowIdle(2_100)
        assertEquals(emptyList<String>(), loadedAhead)
        previous()
        next()
        shadowIdle(2_100)
        assertEquals(emptyList<String>(), loadedAhead)
    }

    // ---- accessibility

    private fun actionsOf(matcher: SemanticsMatcher) =
        compose
            .onNode(matcher)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
            .map { it.label }
            .filter { it == nextLabel || it == previousLabel }

    private val nextLabel by lazy { string(Res.string.reader_next_article) }
    private val previousLabel by lazy { string(Res.string.reader_previous_article) }

    @Test
    fun customActions_pageWhereThereIsAnArticle() {
        launch(opened = "1", order = listOf("1", "2", "3"))
        assertEquals(listOf(nextLabel), actionsOf(hasTestTag("reader-back")))
        assertEquals(listOf(nextLabel), actionsOf(hasText(title("1"))))
        compose.performCustomAction(compose.onNodeWithText(title("1")), nextLabel)
        assertArticle("2")
        assertEquals(listOf(nextLabel, previousLabel), actionsOf(hasText(title("2"))))
        compose.performCustomAction(compose.onNodeWithTag("reader-back"), nextLabel)
        assertArticle("3")
        assertEquals(listOf(previousLabel), actionsOf(hasTestTag("reader-back")))
        compose.performCustomAction(compose.onNodeWithTag("reader-back"), previousLabel)
        assertArticle("2")
        assertEquals(listOf("1", "2", "3", "2"), settled)
    }

    private fun announced(id: String): Boolean? {
        val nodes = compose.onAllNodes(hasContentDescription(title(id))).fetchSemanticsNodes()
        return nodes.singleOrNull()?.config?.contains(SemanticsProperties.LiveRegion)
    }

    @Test
    fun theNewTitle_isAnnounced_theFirstIsNot() {
        launch()
        assertEquals(false, announced("2"))
        next()
        assertEquals(true, announced("3"))
        assertNull(announced("2"))
        previous()
        assertEquals(true, announced("2"))
    }

    @Test
    fun reducedMotion_theActionsDoNotSlide() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        launch()
        compose.mainClock.autoAdvance = false
        val back = compose.onNodeWithTag("reader-back").fetchSemanticsNode()
        val action = back.config[SemanticsActions.CustomActions].first { it.label == nextLabel }
        compose.runOnUiThread { assertTrue(action.action()) }
        repeat(4) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(title("3")).assertIsDisplayed()
        compose.onAllNodes(hasText(title("2"))).assertCountEquals(0)
        assertEquals(listOf("2", "3"), settled)
    }

    // ---- the hint

    private fun hintShown() = compose.onAllNodesWithTag("reader-swipe-hint").fetchSemanticsNodes().isNotEmpty()

    @Test
    fun theHint_isShownOnceEver_forFiveSeconds() {
        hints.swipeHintSeen.value = false
        compose.mainClock.autoAdvance = true
        launch()
        assertTrue(hintShown())
        assertTrue(hints.swipeHintSeen.value)
        shadowIdle(4_000)
        assertTrue(hintShown())
        shadowIdle(1_100)
        assertEquals(false, hintShown())

        // The next reader.
        owner = Owner()
        compose.waitForIdle()
        assertEquals(false, hintShown())
    }

    @Test
    fun theFirstSwipe_takesTheHintAway() {
        hints.swipeHintSeen.value = false
        launch()
        assertTrue(hintShown())
        // Also a swipe that starts on the hint itself.
        compose.onNodeWithTag("reader-swipe-hint").performTouchInput {
            swipe(center, Offset(centerX - 350f, centerY), durationMillis = 200)
        }
        compose.waitForIdle()
        assertArticle("3")
        assertEquals(false, hintShown())
    }

    @Test
    fun withoutANextArticle_theHintWaitsForAnotherReader() {
        hints.swipeHintSeen.value = false
        launch(opened = "4")
        assertEquals(false, hintShown())
        assertEquals(false, hints.swipeHintSeen.value)
    }

    private fun shadowIdle(millis: Long) {
        org.robolectric.shadows.ShadowLooper
            .idleMainLooper(millis, java.util.concurrent.TimeUnit.MILLISECONDS)
        compose.waitForIdle()
    }

    private companion object {
        /** More than any mark-as-read delay. */
        const val LONG_ENOUGH = 600_000L
    }
}
