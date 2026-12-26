package com.code7.techupdates.ui.foryou

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.domain.Story
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.FakeLibrary
import com.code7.techupdates.ui.feed.FeedEvent
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.feed.MainDispatcherRule
import com.code7.techupdates.ui.feed.story
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForYouBrowseViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val library = FakeLibrary()
    private val learner = FakeLearner()
    private val savedState = SavedStateHandle()

    private fun viewModel() = ForYouBrowseViewModel(library, learner, savedState)

    @Test
    fun search_isDebouncedAndTrimmed() =
        runTest(main.dispatcher) {
            val vm = viewModel()
            vm.onSearchTextChange(" rust ")
            assertEquals(ForYouBrowse(" rust ", ForYouFilter()), vm.uiState.value)
            advanceTimeBy(FeedViewModel.SEARCH_DEBOUNCE_MS + 1)
            assertEquals(ForYouBrowse(" rust ", ForYouFilter(query = "rust")), vm.uiState.value)
        }

    @Test
    fun topic_isSelected_andUnknownOnesAreIgnored() {
        val vm = viewModel()
        vm.selectTopic("Security")
        vm.selectTopic("nonsense")
        assertEquals(ForYouFilter(topicId = "Security"), vm.uiState.value.filter)
    }

    @Test
    fun searchAndTopic_areRestored() =
        runTest(main.dispatcher) {
            val before = viewModel()
            before.onSearchTextChange("rust")
            before.selectTopic("AI")
            assertEquals(ForYouBrowse("rust", ForYouFilter("rust", "AI")), viewModel().uiState.value)
        }

    @Test
    fun cards_recordOpens_andImpressionsUnlessSaved() {
        library.later.value = setOf("saved")
        val vm = viewModel()
        vm.onOpen(story("7"), true)
        vm.onCardShown(story("8"))
        vm.onCardShown(story("saved"))
        assertEquals(listOf(SignalKind.OPEN to "7"), learner.recorded)
        assertEquals(listOf("8"), learner.impressionIds)
    }

    @Test
    fun openingAReadableFeedStory_keepsItForTheReader_andLeavesItUnread() {
        val kept = mutableListOf<Story>()
        val vm = ForYouBrowseViewModel(library, learner, savedState, remember = { kept += it })
        val site = story("f:lobsters:1").copy(sourceId = "lobsters")
        vm.onOpen(site, true)
        vm.onOpen(story("7"), true)
        assertEquals(listOf(site), kept)
        assertTrue(library.readHows.isEmpty())
    }

    @Test
    fun toggleLater_canBeUndone() =
        runTest(main.dispatcher) {
            val vm = viewModel()
            vm.uiEvents.test {
                vm.toggleLater(story("7"))
                val event = awaitItem() as FeedEvent.LaterToggled
                assertTrue(event.saved)
                assertEquals(setOf("7"), library.later.value)
                vm.undoToggleLater(event)
                assertTrue(library.later.value.isEmpty())
            }
        }

    @Test
    fun showMarkedRead_fromReader_offersUndo() =
        runTest(main.dispatcher) {
            library.read.value = setOf("7")
            val receipt = ReadReceipt(story("7"), wasLater = false)
            val vm = viewModel()
            vm.uiEvents.test {
                vm.showMarkedRead(receipt)
                val event = awaitItem() as FeedEvent.MarkedRead
                assertEquals(receipt, event.receipt)
                vm.undoMarkRead(event)
                assertTrue(library.read.value.isEmpty())
                assertTrue(library.later.value.isEmpty())
            }
        }

    @Test
    fun markRead_canBeUndone_andRestoresTheBookmark() =
        runTest(main.dispatcher) {
            library.later.value = setOf("7")
            val vm = viewModel()
            vm.uiEvents.test {
                vm.markRead(story("7"))
                val event = awaitItem() as FeedEvent.MarkedRead
                assertEquals(listOf("7" to ReadHow.MANUAL), library.readHows)
                assertEquals(setOf("7"), library.read.value)
                assertTrue(library.later.value.isEmpty())

                vm.undoMarkRead(event)
                assertTrue(library.read.value.isEmpty())
                assertEquals(setOf("7"), library.later.value)

                library.read.value = setOf("7")
                vm.markRead(story("7"))
                expectNoEvents()
            }
        }

    @Test
    fun openingAFeedStory_marksItRead_andSaysSo() =
        runTest(main.dispatcher) {
            val site = story("f:verge:1").copy(sourceId = "verge")
            val vm = viewModel()
            vm.uiEvents.test {
                vm.onOpen(site, false)
                assertEquals(site, (awaitItem() as FeedEvent.MarkedRead).receipt.story)
                assertEquals(listOf(site.id to ReadHow.CONTINUE), library.readHows)

                vm.onOpen(story("7"), true)
                expectNoEvents()
                assertEquals(1, library.readHows.size)
            }
        }
}
