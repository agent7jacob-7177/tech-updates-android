package com.code7.techupdates.ui.sources

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.data.FakeSiteCheck
import com.code7.techupdates.data.FakeSourceDiscovery
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.SiteCheckResult
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.ui.feed.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private fun custom(
    n: Int,
    site: String = "https://site$n.example",
) = Source("c-$n", "Site $n", site, "$site/feed", SourceKind.CUSTOM, enabled = true)

class AddSourceViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val discovery = FakeSourceDiscovery()
    private val settings = FakeSourceSettings()
    private val check = FakeSiteCheck()
    private val stories = FakeFeedStories()

    private fun viewModel() =
        AddSourceViewModel(discovery, settings, stories, check, CoroutineScope(Dispatchers.Unconfined)) { 100L }

    private fun found(source: Source) = Discovery.Found(source, storyCount = 1, latest = emptyList())

    private suspend fun ReceiveTurbine<AddSourceUiState>.awaitLookup(predicate: (Lookup) -> Boolean): Lookup {
        while (true) {
            val state = awaitItem()
            if (predicate(state.lookup)) return state.lookup
        }
    }

    @Test
    fun aFoundSiteIsAddedOnlyOnConfirmAndFetchedAtOnce() =
        runTest {
            val site = custom(1)
            discovery.result = found(site)
            val model = viewModel()
            model.uiState.test {
                model.find("site1.example")
                awaitLookup { it is Lookup.Answer }
                assertTrue(settings.sources.value.none { it.id == site.id })
                assertTrue(stories.refreshes.isEmpty())

                model.add()
                awaitLookup { it == Lookup.Added }
                assertTrue(settings.sources.value.any { it.id == site.id })
                assertEquals(listOf(false), stories.refreshes)
            }
        }

    @Test
    fun aFollowedSiteOfTheStarterListSaysSoWithoutBeingAskedFor() =
        runTest {
            settings.restore("verge")
            val model = viewModel()
            model.uiState.test {
                model.find("www.theverge.com")
                val there = awaitLookup { it is Lookup.AlreadyThere } as Lookup.AlreadyThere
                assertEquals("verge", there.source.id)
                assertTrue(discovery.inputs.isEmpty())
            }
        }

    @Test
    fun aSuggestedSiteIsFollowedAgainAndNotAddedTwice() =
        runTest {
            val lwn = settings.sources.value.first { it.id == "lwn" }
            discovery.result = found(custom(1).copy(name = "Typed", siteUrl = lwn.siteUrl, feedUrl = lwn.feedUrl))
            val before = settings.sources.value.size
            val model = viewModel()
            model.uiState.test {
                model.find("lwn.net")
                val answer = awaitLookup { it is Lookup.Answer } as Lookup.Answer
                assertEquals(lwn, (answer.discovery as Discovery.Found).source)

                model.add()
                awaitLookup { it == Lookup.Added }
                val followed = settings.followed.first()
                assertTrue(followed.any { it.id == "lwn" && it.enabled })
                assertEquals(before, settings.sources.value.size)
                assertEquals(listOf(false), stories.refreshes)
            }
        }

    @Test
    fun aFeedThatTurnsOutToBeAddedSaysSo() =
        runTest {
            val site = custom(1)
            settings.sources.value = listOf(Source.HackerNews) + StarterSources.all + site
            discovery.result = found(site.copy(id = "c-other"))
            val model = viewModel()
            model.uiState.test {
                model.find("short.example/x")
                val there = awaitLookup { it is Lookup.AlreadyThere } as Lookup.AlreadyThere
                assertEquals(site.id, there.source.id)
            }
        }

    @Test
    fun editingTheAddressDropsTheAnswer() =
        runTest {
            discovery.result = Discovery.NoFeed("example.org")
            val model = viewModel()
            model.uiState.test {
                model.find("example.org")
                awaitLookup { it is Lookup.Answer }
                model.addressChanged()
                awaitLookup { it == Lookup.Idle }
                model.add()
                expectNoEvents()
            }
        }

    @Test
    fun twentyAddedSitesAreTheMost() =
        runTest {
            settings.sources.value = listOf(Source.HackerNews) + (1..20).map { custom(it) }
            val model = viewModel()
            model.uiState.test {
                var state = awaitItem()
                while (!state.atLimit) state = awaitItem()
            }
        }

    private val story =
        Story("f:c-1:0", "A story", "https://site1.example/a", "", 0, 0, 0, null, sourceId = "c-1")

    private fun stored(id: String) =
        settings.sources.value
            .first { it.id == id }
            .readsInApp

    @Test
    fun theSiteCanBeAddedWhileTheCheckRunsAndTheAnswerIsStoredLater() =
        runTest {
            val site = custom(1)
            discovery.result = found(site).copy(latest = listOf(story))
            check.result = SiteCheckResult.REFUSED
            val gate = CompletableDeferred<Unit>()
            check.answer = gate
            val model = viewModel()
            model.uiState.test {
                model.find("site1.example")
                awaitLookup { it is Lookup.Answer }
                assertEquals(CheckState.Running, model.uiState.value.check)

                model.add()
                awaitLookup { it == Lookup.Added }
                assertNull(stored(site.id))

                gate.complete(Unit)
                assertEquals(false, stored(site.id))
                assertEquals(listOf(listOf("https://site1.example/a")), check.checks)
                assertEquals(0, check.cancelled)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun eachAnswerIsShownAndStoredWithTheSite() =
        runTest {
            val expected =
                mapOf(
                    SiteCheckResult.READABLE to true,
                    SiteCheckResult.REFUSED to false,
                    SiteCheckResult.UNKNOWN to null,
                )
            expected.entries.forEachIndexed { index, (result, readsInApp) ->
                val site = custom(index)
                discovery.result = found(site)
                check.result = result
                val model = viewModel()
                model.uiState.test {
                    model.find(site.siteUrl)
                    var state = awaitItem()
                    while (state.check != CheckState.Done(result)) state = awaitItem()
                    model.add()
                    awaitLookup { it == Lookup.Added }
                    assertEquals(readsInApp, stored(site.id))
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun anotherAddressStopsTheCheck() =
        runTest {
            discovery.result = found(custom(1))
            check.answer = CompletableDeferred()
            val model = viewModel()
            model.uiState.test {
                model.find("site1.example")
                awaitLookup { it is Lookup.Answer }
                model.addressChanged()
                awaitLookup { it == Lookup.Idle }
                assertEquals(1, check.cancelled)
                cancelAndIgnoreRemainingEvents()
            }
            assertNull(model.uiState.value.check)
        }

    @Test
    fun aVergeFeedIsNotChecked() =
        runTest {
            discovery.result = found(custom(1, "https://theverge.com/tech"))
            settings.sources.value = listOf(Source.HackerNews)
            val model = viewModel()
            model.uiState.test {
                model.find("short.example/x")
                awaitLookup { it is Lookup.Answer }
                assertNull(model.uiState.value.check)
                assertTrue(check.checks.isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aConversationEditionIsNotChecked() =
        runTest {
            discovery.result = found(custom(1, "https://theconversation.com/uk"))
            settings.sources.value = listOf(Source.HackerNews)
            val model = viewModel()
            model.uiState.test {
                model.find("short.example/x")
                awaitLookup { it is Lookup.Answer }
                assertNull(model.uiState.value.check)
                assertTrue(check.checks.isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
