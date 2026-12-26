package com.code7.techupdates.ui.feed

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MySitesViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val verge = StarterSources.all.first()
    private val other = StarterSources.all[1]
    private val hn = story("1")
    private val vergeStory =
        Story("f:${verge.id}:a", "Verge news", "https://v.example/a", "Ann", 0, 0, 900L, null, verge.id)
    private val otherStory =
        Story("f:${other.id}:b", "Other news", "https://o.example/b", "", 0, 0, 800L, null, other.id)

    private val source = FakeFeedSource()
    private val library = FakeLibrary()
    private val learner = FakeLearner()

    // A user who has switched Hacker News on; it starts off.
    private val sources = FakeSourceSettings(listOf(Source.HackerNews.copy(enabled = true)) + StarterSources.all)
    private val feeds = FakeFeedStories(listOf(hn, vergeStory, otherStory))

    private fun enable(vararg on: Source) {
        sources.sources.value =
            sources.sources.value.map { source ->
                source.copy(enabled = source.enabled || on.any { it.id == source.id })
            }
    }

    private fun viewModel(tab: String = "sites") =
        FeedViewModel(
            source,
            library,
            learner,
            FakeSettings(feed = tab),
            nowEpochSec = { 2_000L },
            feedStories = feeds,
            sourceSettings = sources,
        )

    private suspend fun ReceiveTurbine<FeedUiState>.awaitUntil(predicate: (FeedUiState) -> Boolean): FeedUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    private val FeedUiState.stories get() = content as FeedContent.Stories
    private val FeedUiState.ids get() = stories.cards.map { it.story.id }

    private fun FeedUiState.isList() = tab == FeedTab.MY_SITES && content is FeedContent.Stories

    @Test
    fun theTab_isThereOnlyWithASecondSourceOn() =
        runTest {
            val vm = viewModel(tab = "top")
            vm.uiState.test {
                assertFalse(awaitUntil { it.content is FeedContent.Stories }.showMySites)
                enable(verge)
                val shown = awaitUntil { it.showMySites }
                assertEquals(listOf("Hacker News", verge.name), shown.sourceChips.map { it.name })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withHackerNewsOff_aSiteAloneShowsTheTab_withoutAHackerNewsChip() =
        runTest {
            sources.sources.value = listOf(Source.HackerNews.copy(enabled = false)) + StarterSources.all
            enable(verge)
            viewModel(tab = "top").uiState.test {
                assertEquals(listOf(verge.name), awaitUntil { it.showMySites }.sourceChips.map { it.name })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun switchingTheLastSourceOff_whileSelected_fallsBackToTop() =
        runTest {
            enable(verge)
            val settings = FakeSettings(feed = "sites")
            val vm = FeedViewModel(source, library, learner, settings, { 2_000L }, feeds, sources)
            vm.uiState.test {
                awaitUntil { it.isList() }
                sources.setEnabled(verge.id, false)
                val top = awaitUntil { it.tab == FeedTab.TOP && it.content is FeedContent.Stories }
                assertFalse(top.showMySites)
                assertEquals("top", settings.selectedFeed.value)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aSavedMySitesTab_withoutSources_opensTop() =
        runTest {
            viewModel().uiState.test {
                awaitUntil { it.tab == FeedTab.TOP && it.content is FeedContent.Stories }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun feedRows_carryTheSourcesName_andAChipFilters() =
        runTest {
            enable(verge, other)
            val vm = viewModel()
            vm.uiState.test {
                val all = awaitUntil { it.isList() && it.showMySites }
                assertEquals(listOf("1", vergeStory.id, otherStory.id), all.ids)
                assertNull(all.stories.cards[0].sourceName)
                assertEquals(verge.name, all.stories.cards[1].sourceName)
                assertEquals("theverge.com", all.stories.cards[1].domain)

                vm.selectSource(verge.id)
                assertEquals(listOf(vergeStory.id), awaitUntil { it.sourceId == verge.id }.ids)

                // Its source switched off: back to "All".
                sources.setEnabled(verge.id, false)
                assertEquals("", awaitUntil { it.sourceChips.size == 2 }.sourceId)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun readStories_areLeftOut() =
        runTest {
            enable(verge)
            library.read.value = setOf(vergeStory.id)
            viewModel().uiState.test {
                val list = awaitUntil { it.isList() && it.showMySites }.stories
                assertEquals(listOf("1", otherStory.id), list.cards.map { it.story.id })
                assertEquals(1, list.hiddenCount)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun beforeTheFirstRefresh_anEmptyListIsLoading_andOnShownRefreshes() =
        runTest {
            enable(verge)
            feeds.stories.value = emptyList()
            val vm = viewModel()
            vm.onMySitesShown()
            vm.uiState.test {
                val empty = awaitUntil { it.isList() && it.showMySites }
                assertTrue(empty.stories.isEmpty)
                assertNull(empty.stories.offlineSinceEpochSec)
                assertTrue(feeds.refreshes.isNotEmpty() && feeds.refreshes.none { it })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun offlineWithNothingStored_isAnError_andRetryForces() =
        runTest {
            enable(verge)
            feeds.stories.value = emptyList()
            feeds.refreshResult = Result.failure(IllegalStateException("offline"))
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { it.tab == FeedTab.MY_SITES && it.content == FeedContent.Error }
                feeds.refreshResult = Result.success(Unit)
                feeds.stories.value = listOf(vergeStory)
                vm.retry()
                assertEquals(listOf(vergeStory.id), awaitUntil { it.isList() && !it.stories.isEmpty }.ids)
                assertTrue(feeds.refreshes.last())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun offlineWithStoredStories_keepsThem_withTheTimeTheyAreFrom() =
        runTest {
            enable(verge)
            sources.statuses.value = mapOf(verge.id to SourceStatus(1_500L, failing = true))
            feeds.refreshResult = Result.failure(IllegalStateException("offline"))
            val vm = viewModel()
            vm.uiState.test {
                val list = awaitUntil { it.isList() && it.stories.offlineSinceEpochSec != null }.stories
                assertEquals(1_500L, list.offlineSinceEpochSec)
                assertEquals(3, list.cards.size)

                // Opening the tab again tries at once, whatever the sources' age.
                feeds.refreshResult = Result.success(Unit)
                vm.onMySitesShown()
                assertTrue(feeds.refreshes.last())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun search_filtersTheTitles() =
        runTest {
            enable(verge, other)
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { it.isList() }
                vm.onSearchTextChange("verge")
                assertEquals(listOf(vergeStory.id), awaitUntil { it.query == "verge" && it.isList() }.ids)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun openingAFeedStory_recordsTheOpenAndMarksItRead_butKeepsNothingForTheReader() =
        runTest {
            enable(verge)
            val vm = viewModel()
            vm.onOpen(vergeStory, false)
            assertEquals(listOf(SignalKind.OPEN to vergeStory.id), learner.recorded)
            assertEquals(listOf(vergeStory.id to ReadHow.CONTINUE), library.readHows)
            assertNull(source.story(vergeStory.id))
        }

    @Test
    fun openingAReadableFeedStory_keepsItForTheReader_andLeavesItUnread() =
        runTest {
            enable(verge)
            val vm = viewModel()
            val site = vergeStory.copy(id = "f:lobsters:1", sourceId = "lobsters")
            vm.onOpen(site, true)
            assertEquals(listOf(SignalKind.OPEN to site.id), learner.recorded)
            assertTrue(library.readHows.isEmpty())
            assertEquals(site, source.story(site.id))
        }
}
