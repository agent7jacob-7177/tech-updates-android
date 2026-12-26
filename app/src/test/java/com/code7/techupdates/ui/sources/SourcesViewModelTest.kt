package com.code7.techupdates.ui.sources

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.data.FakeSourceSettings
import com.code7.techupdates.data.SourceStatus
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.ui.feed.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

private const val NOW = 10_000L

private val Custom =
    Source("c-1", "Example", "https://example.com", "https://example.com/feed", SourceKind.CUSTOM, enabled = true)

class SourcesViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val settings = FakeSourceSettings(listOf(Source.HackerNews) + StarterSources.all + Custom)
    private val hidden = FakeHiddenSites(listOf("twitter.com"))

    private fun viewModel() = SourcesViewModel(settings, hidden) { NOW }

    private suspend fun ReceiveTurbine<SourcesUiState>.awaitUntil(
        predicate: (SourcesUiState) -> Boolean,
    ): SourcesUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    private fun SourcesUiState.item(id: String) = items.firstOrNull { it.source.id == id }

    @Test
    fun showsSourcesWithTheirStatusAndHiddenSites() =
        runTest {
            val status = SourceStatus(lastSuccessAtEpochSec = 1L, failing = true)
            settings.statuses.value = mapOf("lwn" to status)
            viewModel().uiState.test {
                val state = awaitUntil { !it.isLoading }
                assertEquals(settings.sources.value, state.items.map { it.source })
                assertEquals(status, state.item("lwn")?.status)
                assertNull(state.item("nasa")?.status)
                assertEquals(listOf("twitter.com"), state.hidden)
                assertEquals(NOW, state.nowEpochSec)
            }
        }

    @Test
    fun switchesSourcesAndShowsHiddenSites() =
        runTest {
            val model = viewModel()
            model.uiState.test {
                model.setEnabled("lwn", true)
                awaitUntil { it.item("lwn")?.source?.enabled == true }
                model.setEnabled("hn", false)
                awaitUntil { it.item("hn")?.source?.enabled == false }
                model.setEnabled("hn", true)
                awaitUntil { it.item("hn")?.source?.enabled == true }
                model.showSite("twitter.com")
                awaitUntil { !it.isLoading && it.hidden.isEmpty() }
            }
        }

    @Test
    fun renamesAnAddedSiteThroughItsDialog() =
        runTest {
            val model = viewModel()
            model.uiState.test {
                model.requestRename(Custom.id)
                awaitUntil { it.renaming?.source?.id == Custom.id }
                model.rename("New name")
                val state = awaitUntil { it.item(Custom.id)?.source?.name == "New name" }
                assertNull(state.renaming)
            }
        }

    @Test
    fun removesAnAddedSiteOnlyAfterConfirming() =
        runTest {
            val model = viewModel()
            model.uiState.test {
                model.requestRemove(Custom.id)
                awaitUntil { it.removing?.source?.id == Custom.id }
                model.dismissDialog()
                val kept = awaitUntil { !it.isLoading && it.removing == null }
                assertEquals(Custom, kept.item(Custom.id)?.source)
                // Nothing is open, so nothing is removed.
                model.confirmRemove()

                model.requestRemove(Custom.id)
                awaitUntil { it.removing != null }
                model.confirmRemove()
                val state = awaitUntil { it.item(Custom.id) == null }
                assertNull(state.removing)
            }
        }

    @Test
    fun aBundledSourceHasNoDialog() =
        runTest {
            val model = viewModel()
            model.uiState.test {
                awaitUntil { !it.isLoading }
                model.requestRemove("lwn")
                model.setEnabled("lwn", true)
                val state = awaitUntil { it.item("lwn")?.source?.enabled == true }
                assertNull(state.removing)
            }
        }
}
