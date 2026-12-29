package com.code7.techupdates.ui.reader

import com.code7.techupdates.data.local.SwipeHintSettings
import com.code7.techupdates.ui.feed.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The hint of [ReaderPagesViewModel], on virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReaderPagesViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val main = MainDispatcherRule(dispatcher)

    private val scope = TestScope(dispatcher)
    private val settings =
        object : SwipeHintSettings {
            override val swipeHintSeen = MutableStateFlow(false)

            override suspend fun setSwipeHintSeen() {
                swipeHintSeen.value = true
            }
        }

    private fun pages(opened: String = "1"): ReaderPagesViewModel {
        val order = listOf("1", "2")
        val ahead = LoadAhead(order, opened, MutableStateFlow(false)) { Result.success(Unit) }
        return ReaderPagesViewModel(order, opened, ahead, settings)
    }

    @Test
    fun theHint_isUpForFiveSeconds_onceEver() =
        scope.runTest {
            val first = pages()
            runCurrent()
            assertEquals(true to true, first.showHint.value to settings.swipeHintSeen.value)
            advanceTimeBy(4_999)
            assertEquals(true, first.showHint.value)
            advanceTimeBy(2)
            assertEquals(false, first.showHint.value)

            val second = pages()
            runCurrent()
            assertEquals(false, second.showHint.value)
        }

    @Test
    fun aSwipe_takesItAwayForGood() =
        scope.runTest {
            val pages = pages()
            runCurrent()
            pages.onSwipe()
            assertEquals(false, pages.showHint.value)
            advanceTimeBy(10_000)
            assertEquals(false to true, pages.showHint.value to settings.swipeHintSeen.value)
        }

    @Test
    fun onTheLastArticle_itWaitsForAnotherReader() =
        scope.runTest {
            val pages = pages(opened = "2")
            runCurrent()
            assertEquals(false to false, pages.showHint.value to settings.swipeHintSeen.value)
        }
}
