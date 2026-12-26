package com.code7.techupdates.ui.feed

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.LearnerEvent
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOW = 1_800_000_000L
private const val DAY = 24 * 60 * 60L

/** Top, Latest and This week with websites on (docs/SOURCES_V2_PLAN.md). */
class MixedFeedViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val lwn = StarterSources.all.first { it.id == "lwn" }
    private val source = FakeFeedSource()
    private val library = FakeLibrary()
    private var learner: LearnerStore = FakeLearner()
    private val sources = FakeSourceSettings(listOf(Source.HackerNews, lwn.copy(enabled = true)))
    private val fresh = post("new", 2, "Kernel news")
    private val old = post("old", 9, "Old space news")
    private val feeds = FakeFeedStories(listOf(fresh, old))
    private val hidden = FakeHiddenSites()

    private fun post(
        key: String,
        days: Int,
        title: String,
    ) = Story("f:lwn:$key", title, "https://lwn.net/$key", "", 0, 0, NOW - days * DAY, null, "lwn")

    private fun viewModel(tab: String = "top") =
        FeedViewModel(
            source,
            library,
            learner,
            FakeSettings(feed = tab),
            nowEpochSec = { NOW },
            feedStories = feeds,
            sourceSettings = sources,
            hiddenSites = hidden,
            computeDispatcher = main.dispatcher,
        )

    private suspend fun ReceiveTurbine<FeedUiState>.awaitList(
        predicate: (FeedUiState, FeedContent.Stories) -> Boolean = { _, _ -> true },
    ): FeedContent.Stories {
        while (true) {
            val state = awaitItem()
            val content = state.content
            if (content is FeedContent.Stories && predicate(state, content)) return content
        }
    }

    private val FeedContent.Stories.ids get() = cards.map { it.story.id }

    private fun hackerNewsOff() {
        sources.sources.value = listOf(Source.HackerNews.copy(enabled = false), lwn.copy(enabled = true))
    }

    @Test
    fun top_placesTheFreshPost_andTheOldOneLast_withTheSourcesName() =
        runTest {
            viewModel().uiState.test {
                val list = awaitList()
                assertEquals(listOf("1", fresh.id, "2", old.id), list.ids)
                assertEquals("LWN", list.cards[1].sourceName)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf(false), feeds.refreshes)
        }

    @Test
    fun loadingMore_keepsWhatIsThere_andAddsAfterIt() =
        runTest {
            source.responses[0] = Result.success(page("1", "2", nbPages = 2))
            source.responses[1] = Result.success(page("3", "4", page = 1, nbPages = 2))
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(listOf("1", fresh.id, "2"), awaitList().ids)
                vm.loadMore()
                val list = awaitList { _, list -> !list.canLoadMore }
                assertEquals(listOf("1", fresh.id, "2", "3", "4", old.id), list.ids)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withHackerNewsOff_noListAsksIt() =
        runTest {
            hackerNewsOff()
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(listOf(fresh.id, old.id), awaitList().ids)
                vm.selectTab(FeedTab.LATEST)
                awaitList { state, _ -> state.tab == FeedTab.LATEST }
                vm.selectTab(FeedTab.WEEK)
                assertEquals(listOf(fresh.id), awaitList { state, _ -> state.tab == FeedTab.WEEK }.ids)
                vm.refresh()
                vm.loadMore()
                cancelAndIgnoreRemainingEvents()
            }
            assertTrue(source.requests.isEmpty())
            assertTrue(feeds.refreshes.last())
        }

    @Test
    fun switchingHackerNewsOff_takesItOffTheListOnScreen() =
        runTest {
            viewModel().uiState.test {
                awaitList()
                sources.setEnabled(Source.HN_ID, false)
                assertEquals(listOf(fresh.id, old.id), awaitList { _, list -> "1" !in list.ids }.ids)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withNothingOn_theStateSaysSo() =
        runTest {
            sources.sources.value = listOf(Source.HackerNews.copy(enabled = false), lwn)
            viewModel().uiState.test {
                assertTrue(awaitList { state, _ -> state.noSource }.isEmpty)
                cancelAndIgnoreRemainingEvents()
            }
            assertTrue(source.requests.isEmpty())
        }

    @Test
    fun aFailingHackerNews_doesNotBlockTheSites() =
        runTest {
            source.responses[0] = Result.failure(IllegalStateException("down"))
            viewModel().uiState.test {
                val list = awaitList()
                assertEquals(listOf(fresh.id, old.id), list.ids)
                assertNull(list.offlineSinceEpochSec)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun offline_showsTheStoredStories_withTheBanner() =
        runTest {
            source.responses[0] = Result.failure(IllegalStateException("offline"))
            feeds.refreshResult = Result.failure(IllegalStateException("offline"))
            sources.statuses.value = mapOf("lwn" to SourceStatus(1_500L, failing = true))
            viewModel().uiState.test {
                assertEquals(1_500L, awaitList { _, list -> list.offlineSinceEpochSec != null }.offlineSinceEpochSec)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aFailingSite_bringsNoBanner_whileHackerNewsAnswers() =
        runTest {
            feeds.refreshResult = Result.failure(IllegalStateException("down"))
            sources.statuses.value = mapOf("lwn" to SourceStatus(1_500L, failing = true))
            viewModel().uiState.test {
                assertNull(awaitList().offlineSinceEpochSec)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theSiteFilter_narrowsToOneSource() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitList()
                vm.selectSource("lwn")
                assertEquals(listOf(fresh.id, old.id), awaitList { state, _ -> state.sourceId == "lwn" }.ids)
                vm.selectSource(Source.HN_ID)
                assertEquals(listOf("1", "2"), awaitList { state, _ -> state.sourceId == Source.HN_ID }.ids)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun searchAndTopic_workOnTheStoredHeadlines() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                awaitList()
                vm.selectTopic("Space")
                awaitList { state, list -> state.topicId == "Space" && fresh.id !in list.ids && old.id in list.ids }
                vm.selectTopic("")
                vm.onSearchTextChange("kernel")
                val found = awaitList { state, list -> state.query == "kernel" && old.id !in list.ids }
                assertTrue(fresh.id in found.ids)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun hiddenSites_applyToHackerNewsOnly() =
        runTest {
            hidden.hidden.value = listOf("lwn.net", "example.com")
            viewModel().uiState.test {
                assertEquals(listOf(fresh.id, old.id), awaitList().ids)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun learnedOpens(count: Int): LearnerStore =
        object : LearnerStore by FakeLearner() {
            override fun events(): Flow<List<LearnerEvent>> =
                flowOf(
                    (1..count).map {
                        LearnerEvent(SignalKind.READ, story("9$it", title = "Quantum computing $it"), it.toLong())
                    },
                )

            override fun impressions() = flowOf(emptyList<com.code7.techupdates.data.Impression>())
        }

    private fun likedSecond() {
        source.responses[0] =
            Result.success(
                page("1").copy(stories = listOf(story("1"), story("2", title = "Quantum computing again"))),
            )
    }

    @Test
    fun threeLearnedStories_reorderWithinTheMix() =
        runTest {
            likedSecond()
            learner = learnedOpens(3)
            viewModel().uiState.test {
                assertEquals(listOf("2", fresh.id, "1", old.id), awaitList().ids)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun twoLearnedStories_doNotReorder() =
        runTest {
            likedSecond()
            learner = learnedOpens(2)
            viewModel().uiState.test {
                assertEquals(listOf("1", fresh.id, "2", old.id), awaitList().ids)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
