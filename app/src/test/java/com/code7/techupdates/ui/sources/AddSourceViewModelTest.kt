package com.code7.techupdates.ui.sources

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.data.FakeSourceDiscovery
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.ui.feed.MainDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
    private val stories = FakeFeedStories()

    private fun viewModel() =
        AddSourceViewModel(discovery, settings, stories, CoroutineScope(Dispatchers.Unconfined)) { 100L }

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
    fun aSiteOfTheStarterListSaysSoWithoutBeingAskedFor() =
        runTest {
            val model = viewModel()
            model.uiState.test {
                model.find("www.theverge.com")
                val there = awaitLookup { it is Lookup.AlreadyThere } as Lookup.AlreadyThere
                assertEquals("verge", there.source.id)
                assertTrue(discovery.inputs.isEmpty())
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
}
