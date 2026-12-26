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

private const val NOW = 2_000L

/** The "Sites" filter of Top, Latest and This week, and what they say without stories. */
class SiteFilterViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val verge = StarterSources.all.first()
    private val other = StarterSources.all[1]
    private val vergeStory =
        Story("f:${verge.id}:a", "Verge news", "https://v.example/a", "Ann", 0, 0, 900L, null, verge.id)
    private val otherStory =
        Story("f:${other.id}:b", "Other news", "https://o.example/b", "", 0, 0, 800L, null, other.id)

    private val source = FakeFeedSource()
    private val library = FakeLibrary()
    private val learner = FakeLearner()
    private val sources = FakeSourceSettings(listOf(Source.HackerNews) + StarterSources.all)
    private val feeds = FakeFeedStories(listOf(vergeStory, otherStory))

    private fun enable(vararg on: Source) {
        sources.sources.value =
            sources.sources.value.map { source ->
                source.copy(enabled = source.enabled || on.any { it.id == source.id })
            }
    }

    private fun hackerNewsOff() {
        sources.sources.value =
            sources.sources.value.map { if (it.id == Source.HN_ID) it.copy(enabled = false) else it }
    }

    private fun viewModel(settings: FakeSettings = FakeSettings(feed = "new")) =
        FeedViewModel(
            source,
            library,
            learner,
            settings,
            nowEpochSec = { NOW },
            feedStories = feeds,
            sourceSettings = sources,
            computeDispatcher = main.dispatcher,
        )

    private suspend fun ReceiveTurbine<FeedUiState>.awaitUntil(predicate: (FeedUiState) -> Boolean): FeedUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    private val FeedUiState.stories get() = content as FeedContent.Stories
    private val FeedUiState.ids get() = stories.cards.map { it.story.id }

    private fun FeedUiState.isList() = content is FeedContent.Stories

    @Test
    fun aSavedMySitesTab_opensTop() =
        runTest {
            enable(verge)
            viewModel(FakeSettings(feed = "sites")).uiState.test {
                assertEquals(FeedTab.TOP, awaitUntil { it.isList() }.tab)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theFilter_isOfferedFromTwoSources() =
        runTest {
            viewModel().uiState.test {
                assertFalse(awaitUntil { it.isList() }.showSiteFilter)
                enable(verge)
                val shown = awaitUntil { it.showSiteFilter }
                assertEquals(listOf("Hacker News", verge.name), shown.sites.map { it.name })
                assertEquals("theverge.com", shown.sites[1].domain)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun onlyHackerNewsAlone_keepsRanks() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                assertTrue(awaitUntil { it.isList() }.ranked)
                enable(verge)
                assertFalse(awaitUntil { it.showSiteFilter && it.isList() }.ranked)
                vm.selectSource(Source.HN_ID)
                assertTrue(awaitUntil { it.sourceId == Source.HN_ID }.ranked)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun thePick_followsToTheOtherTabs_andIsForgottenWithItsSource() =
        runTest {
            enable(verge, other)
            val vm = viewModel()
            vm.uiState.test {
                val all = awaitUntil { it.isList() }
                assertEquals(
                    verge.name,
                    all.stories.cards
                        .first { it.story.id == vergeStory.id }
                        .sourceName,
                )

                vm.selectSource(verge.id)
                assertEquals(listOf(vergeStory.id), awaitUntil { it.sourceId == verge.id }.ids)
                vm.selectTab(FeedTab.TOP)
                assertEquals(verge.id, awaitUntil { it.tab == FeedTab.TOP && it.isList() }.sourceId)

                // Switched off: back to all sites, and still so when it is switched on again.
                sources.setEnabled(verge.id, false)
                assertEquals("", awaitUntil { it.sites.size == 2 }.sourceId)
                sources.setEnabled(verge.id, true)
                assertEquals("", awaitUntil { it.sites.size == 3 }.sourceId)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun thePick_endsWhenOnlyItsSourceIsLeft() =
        runTest {
            enable(verge)
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { it.isList() }
                vm.selectSource(verge.id)
                awaitUntil { it.sourceId == verge.id }
                sources.setEnabled(Source.HN_ID, false)
                val alone = awaitUntil { !it.showSiteFilter }
                assertEquals("", alone.sourceId)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun readStories_areLeftOut() =
        runTest {
            enable(verge)
            library.read.value = setOf(vergeStory.id)
            viewModel().uiState.test {
                val list = awaitUntil { it.isList() }.stories
                assertFalse(vergeStory.id in list.cards.map { it.story.id })
                assertEquals(1, list.hiddenCount)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aSiteWithoutStoriesYet_saysSo_alsoWhenPicked() =
        runTest {
            enable(verge, other)
            hackerNewsOff()
            feeds.stories.value = listOf(otherStory)
            val vm = viewModel()
            vm.uiState.test {
                assertFalse(awaitUntil { it.isList() && !it.stories.isEmpty }.noStoriesYet)
                vm.selectSource(verge.id)
                val empty = awaitUntil { it.sourceId == verge.id && it.isList() }
                assertTrue(empty.stories.isEmpty)
                assertTrue(empty.noStoriesYet)
                assertFalse(empty.noSource)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aSearchWithNoHit_isNotASiteWithoutStories() =
        runTest {
            enable(verge)
            hackerNewsOff()
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { it.isList() }
                vm.onSearchTextChange("nothing like this")
                val none = awaitUntil { it.query.isNotEmpty() && it.isList() && it.stories.isEmpty }
                assertFalse(none.noStoriesYet)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun beingShown_refreshesWhatIsDue() =
        runTest {
            enable(verge)
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { it.isList() }
                val before = feeds.refreshes.size
                vm.onShown()
                assertEquals(before + 1, feeds.refreshes.size)
                assertFalse(feeds.refreshes.last())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun offlineWithNothingStored_isAnError_andRetryForces() =
        runTest {
            enable(verge)
            hackerNewsOff()
            feeds.stories.value = emptyList()
            feeds.refreshResult = Result.failure(IllegalStateException("offline"))
            val vm = viewModel()
            vm.uiState.test {
                awaitUntil { it.content == FeedContent.Error }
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
            hackerNewsOff()
            sources.statuses.value = mapOf(verge.id to SourceStatus(1_500L, failing = true))
            feeds.refreshResult = Result.failure(IllegalStateException("offline"))
            val vm = viewModel()
            vm.uiState.test {
                val list = awaitUntil { it.isList() && it.stories.offlineSinceEpochSec != null }.stories
                assertEquals(1_500L, list.offlineSinceEpochSec)
                assertEquals(1, list.cards.size)

                // Coming back tries at once, whatever the sources' age.
                feeds.refreshResult = Result.success(Unit)
                vm.onShown()
                assertTrue(feeds.refreshes.last())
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
