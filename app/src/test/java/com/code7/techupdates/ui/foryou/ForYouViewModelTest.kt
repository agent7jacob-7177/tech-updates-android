package com.code7.techupdates.ui.foryou

import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.ui.feed.FakeLibrary
import com.code7.techupdates.ui.feed.MainDispatcherRule
import com.code7.techupdates.ui.feed.story
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForYouViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val rust = story("rust", "Rust compiler internals", points = 20, url = "https://rust-lang.org/a")
    private val popular = story("popular", "Quarterly earnings call", points = 400, url = "https://news.test/b")
    private val middling = story("middling", "Gardening in autumn", points = 90, url = "https://garden.test/c")
    private val source = FakeCandidates(listOf(rust, popular, middling))
    private val library = FakeLibrary()
    private val learner = FakeLearnerData()
    private var trainings = 0

    private fun TestScope.viewModel(): ForYouViewModel {
        val cache =
            ModelCache(main.dispatcher) {
                trainings++
                trainModel(it)
            }
        val vm = ForYouViewModel(source, library, learner, { NOW }, main.dispatcher, cache)
        vm.uiState.launchIn(backgroundScope)
        return vm
    }

    private val ForYouViewModel.picks get() = uiState.value.content as ForYouContent.Picks
    private val ForYouViewModel.ids get() = picks.cards.map { it.story.id }
    private val ForYouViewModel.insights get() = uiState.value.insights!!

    private suspend fun likesRust(count: Int = 3) {
        (1..count).forEach {
            learner.record(SignalKind.READ, story("r$it", "Rust compiler notes $it", url = "https://rust-lang.org/$it"))
        }
    }

    @Test
    fun coldStart_ranksByPopularity_withoutReasonsOrInterestSearches() =
        runTest {
            likesRust(count = 2)
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()

            assertEquals(listOf("popular", "middling", "rust"), vm.ids)
            assertTrue(vm.picks.cards.all { it.why.isEmpty() })
            assertEquals(Insights(isReady = false, positives = 2, interests = emptyList()), vm.insights)
            assertEquals(2, vm.insights.progress)
            assertEquals(3, source.requests.size)
        }

    @Test
    fun ready_ranksByAffinity_explainsPicks_andSearchesInterests() =
        runTest {
            likesRust()
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()

            assertEquals(listOf("rust", "popular", "middling"), vm.ids)
            assertTrue(
                vm.picks.cards
                    .first()
                    .why
                    .isNotEmpty(),
            )
            assertTrue(vm.insights.isReady)
            assertEquals(3, vm.insights.positives)
            assertTrue(vm.insights.interests.isNotEmpty())
            val queries = source.requests.mapNotNull { it.params["query"] }
            assertEquals(vm.insights.interests.take(ForYouViewModel.QUERY_INTERESTS), queries)
            assertEquals(NOW, vm.picks.updatedAtEpochSec)
        }

    @Test
    fun pool_excludesReadAndSaved_andAppliesSearchAndTopic() =
        runTest {
            library.read.value = setOf("popular")
            library.later.value = setOf("middling")
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()
            assertEquals(listOf("rust"), vm.ids)
            assertEquals(0, vm.picks.hiddenCount)

            library.read.value = emptySet()
            library.later.value = emptySet()
            vm.show(ForYouFilter(query = "EARNINGS"))
            runCurrent()
            assertEquals(listOf("popular"), vm.ids)

            vm.show(ForYouFilter(topicId = "Programming"))
            runCurrent()
            assertEquals(listOf("rust"), vm.ids)
        }

    @Test
    fun savingKeepsTheCard_readingHidesIt() =
        runTest {
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()

            library.later.value = setOf("rust")
            runCurrent()
            assertTrue(
                vm.picks.cards
                    .single { it.story.id == "rust" }
                    .isSaved,
            )

            library.read.value = setOf("rust")
            runCurrent()
            assertEquals(listOf("popular", "middling"), vm.ids)
            assertEquals(1, vm.picks.hiddenCount)
        }

    @Test
    fun listStaysPut_untilTheTabIsEnteredAgainOrRefreshed() =
        runTest {
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()
            likesRust()
            advanceTimeBy(ForYouViewModel.RETRAIN_DEBOUNCE_MS + 1)
            vm.show(ForYouFilter())
            runCurrent()
            assertEquals(listOf("popular", "middling", "rust"), vm.ids)
            assertEquals(3, source.requests.size)

            vm.onTabEntered()
            vm.show(ForYouFilter())
            runCurrent()
            assertEquals("rust", vm.ids.first())

            val requests = source.requests.size
            vm.refresh()
            runCurrent()
            assertTrue(source.requests.size > requests)
        }

    @Test
    fun enteringTheTabAgain_keepsTheListUntilTheNewRankingIsReady() =
        runTest {
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()
            val contents = mutableListOf<ForYouUiState>()
            vm.uiState.onEach { contents += it }.launchIn(backgroundScope)
            likesRust()
            vm.onTabEntered()
            vm.show(ForYouFilter())
            runCurrent()
            assertEquals("rust", vm.ids.first())
            assertTrue(contents.none { it.content == ForYouContent.Loading })

            vm.show(ForYouFilter(topicId = "Programming"))
            runCurrent()
            assertEquals(listOf("rust"), vm.ids)
        }

    @Test
    fun model_retrainsOnceAfterABurstOfChanges_andIsReused() =
        runTest {
            val vm = viewModel()
            advanceTimeBy(ForYouViewModel.RETRAIN_DEBOUNCE_MS + 1)
            assertEquals(1, trainings)

            likesRust()
            advanceTimeBy(ForYouViewModel.RETRAIN_DEBOUNCE_MS - 1)
            assertEquals(1, trainings)
            advanceTimeBy(2)
            assertEquals(2, trainings)

            vm.show(ForYouFilter())
            runCurrent()
            assertEquals(2, trainings)
        }

    @Test
    fun reset_forgetsLearning_andReturnsToColdStart() =
        runTest {
            likesRust()
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()

            vm.reset()
            runCurrent()

            assertEquals(1, learner.resets)
            assertEquals(Insights(isReady = false, positives = 0, interests = emptyList()), vm.insights)
            assertEquals(listOf("popular", "middling", "rust"), vm.ids)
        }

    @Test
    fun partialFailureKeepsOtherSources_totalFailureShowsError_thenRetryRecovers() =
        runTest {
            source.failing = { it.endpoint == "search_by_date" }
            val vm = viewModel()
            vm.show(ForYouFilter())
            runCurrent()
            assertEquals(3, vm.ids.size)

            source.failing = { true }
            vm.retry()
            runCurrent()
            assertEquals(ForYouContent.Error, vm.uiState.value.content)
            assertEquals(0, vm.insights.positives)

            source.failing = { false }
            vm.retry()
            runCurrent()
            assertEquals(3, vm.ids.size)
        }

    private companion object {
        const val NOW = 2_000_000L
    }

    private val verge = StarterSources.all.first()

    private fun site(
        id: String,
        url: String,
        at: Long = NOW,
    ) = story(id, "Notes of a website", points = 0, url = url).copy(sourceId = verge.id, createdAtEpochSec = at)

    private fun TestScope.withFeeds(vararg feeds: Story): ForYouViewModel {
        val vm =
            ForYouViewModel(
                source,
                library,
                learner,
                { NOW },
                main.dispatcher,
                ModelCache(main.dispatcher, ::trainModel),
                FakeFeedStories(feeds.toList()),
                FakeSourceSettings(),
            )
        vm.uiState.launchIn(backgroundScope)
        return vm
    }

    @Test
    fun coldStart_sitesAndHackerNewsTakeTurns_andCardsCarryTheSourcesName() =
        runTest {
            val vm =
                withFeeds(
                    site("f:verge:older", "https://elsewhere.test/a", at = NOW - 60),
                    site("f:verge:newer", "https://elsewhere.test/b"),
                )
            vm.show(ForYouFilter())
            runCurrent()

            // Hacker News by points, the site newest first, one of each per round.
            assertEquals(listOf("popular", "f:verge:newer", "middling", "f:verge:older", "rust"), vm.ids)
            val card = vm.picks.cards[1]
            assertEquals(verge.name, card.sourceName)
            assertEquals("theverge.com", card.domain)
            assertEquals(0, card.story.points)
        }

    @Test
    fun siteStories_giveReasons_fromWhatWasReadOnThatSite() =
        runTest {
            (1..3).forEach {
                learner.record(SignalKind.READ, site("f:verge:r$it", "https://elsewhere.test/read$it"))
            }
            val vm = withFeeds(site("f:verge:new", "https://elsewhere.test/new"))
            vm.show(ForYouFilter())
            runCurrent()

            val card = vm.picks.cards.single { it.story.id == "f:verge:new" }
            assertEquals("f:verge:new", vm.ids.first())
            assertTrue(card.why.isNotEmpty())

            vm.reset()
            runCurrent()

            assertEquals(Insights(isReady = false, positives = 0, interests = emptyList()), vm.insights)
            assertTrue(vm.picks.cards.all { it.why.isEmpty() })
            assertEquals(listOf("popular", "f:verge:new", "middling", "rust"), vm.ids)
        }

    @Test
    fun aFeedStoryAtAHackerNewsAddress_orAlreadyRead_isLeftOut() =
        runTest {
            library.read.value = setOf("f:verge:2")
            val vm =
                withFeeds(
                    site("f:verge:1", "http://www.news.test/b/"),
                    site("f:verge:2", "https://read.test/a"),
                    // The front page of "My sites": For you has its own.
                    story("999", url = "https://front.test/a"),
                )
            vm.show(ForYouFilter())
            runCurrent()

            assertEquals(listOf("popular", "middling", "rust"), vm.ids)
        }

    @Test
    fun hiddenSites_leaveTheHackerNewsPicks_butNotAWebsitesOwnStories() =
        runTest {
            val vm =
                ForYouViewModel(
                    source,
                    library,
                    learner,
                    { NOW },
                    main.dispatcher,
                    ModelCache(main.dispatcher, ::trainModel),
                    FakeFeedStories(listOf(site("f:verge:1", "https://news.test/b"))),
                    FakeSourceSettings(),
                    FakeHiddenSites(listOf("news.test")),
                )
            vm.uiState.launchIn(backgroundScope)
            vm.show(ForYouFilter())
            runCurrent()

            assertEquals(listOf("middling", "f:verge:1", "rust"), vm.ids)
        }

    @Test
    fun feedStoriesOlderThan14Days_areNotCandidates() =
        runTest {
            val limit = NOW - ForYouViewModel.FEED_MAX_AGE_SEC
            val vm =
                withFeeds(
                    site("f:verge:edge", "https://edge.test/a", at = limit),
                    site("f:verge:old", "https://old.test/a", at = limit - 1),
                )
            vm.show(ForYouFilter())
            runCurrent()

            assertEquals(14 * 24 * 60 * 60L, ForYouViewModel.FEED_MAX_AGE_SEC)
            assertTrue("f:verge:edge" in vm.ids)
            assertTrue("f:verge:old" !in vm.ids)
        }

    @Test
    fun hidingASite_takesItOffTheListOnScreen_withoutANewRanking() =
        runTest {
            val hidden = FakeHiddenSites()
            val vm =
                ForYouViewModel(
                    source,
                    library,
                    learner,
                    { NOW },
                    main.dispatcher,
                    ModelCache(main.dispatcher, ::trainModel),
                    hiddenSites = hidden,
                )
            vm.uiState.launchIn(backgroundScope)
            vm.show(ForYouFilter())
            runCurrent()
            val requests = source.requests.size

            hidden.hide("news.test")
            runCurrent()

            assertEquals(listOf("middling", "rust"), vm.ids)
            assertEquals(0, vm.picks.hiddenCount)
            assertEquals(requests, source.requests.size)
        }
}
