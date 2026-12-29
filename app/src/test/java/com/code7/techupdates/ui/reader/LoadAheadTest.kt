package com.code7.techupdates.ui.reader

import com.code7.techupdates.data.NetworkStatus
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The rules of [LoadAhead], on virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class LoadAheadTest {
    private val unmetered = MutableStateFlow(true)

    /** Story and time of each request. */
    private val requests = mutableListOf<Pair<String, Long>>()
    private var answer: suspend () -> Result<Unit> = { Result.success(Unit) }

    private fun TestScope.loadAhead(
        opened: String = "2",
        allowed: Flow<Boolean> = unmetered,
    ) = LoadAhead(listOf("1", "2", "3", "4"), opened, allowed) { id ->
        requests += id to currentTime
        answer()
    }

    private fun limited() = Result.failure<Unit>(ReaderException(ReaderFailure.RATE_LIMITED, status = 429))

    @Test
    fun forwardAtFirst_afterTwoSeconds() =
        runTest {
            assertEquals("3", loadAhead().run())
            assertEquals(listOf("3" to 2_000L), requests)
        }

    @Test
    fun followsTheLastSwipe() =
        runTest {
            val ahead = loadAhead()
            ahead.onSettled("3")
            assertEquals("4", ahead.run())
            ahead.onSettled("2")
            assertEquals("1", ahead.run())
            // The same page again (a rotation) is no swipe.
            ahead.onSettled("2")
            assertEquals("1", ahead.run())
        }

    @Test
    fun nothingBeyondTheEnds() =
        runTest {
            val ahead = loadAhead()
            ahead.onSettled("4")
            assertNull(ahead.run())
            ahead.onSettled("1")
            assertNull(ahead.run())
            assertEquals(emptyList<Pair<String, Long>>(), requests)
        }

    @Test
    fun leavingWithinTheDelay_fetchesNothing() =
        runTest {
            val ahead = loadAhead()
            val job = launch { ahead.run() }
            advanceTimeBy(1_999)
            job.cancel()
            advanceTimeBy(10_000)
            assertEquals(emptyList<Pair<String, Long>>(), requests)
        }

    @Test
    fun notWhileItIsNotAllowed() =
        runTest {
            unmetered.value = false
            val ahead = loadAhead()
            assertNull(ahead.run())
            unmetered.value = true
            assertEquals("3", ahead.run())
            assertEquals(listOf("3"), requests.map { it.first })
        }

    /** The platforms' network listeners start with "metered" and correct themselves a moment later. */
    @Test
    fun waitsForTheNetworksRealAnswer() =
        runTest {
            val late =
                flow {
                    emit(false)
                    delay(100)
                    emit(true)
                }
            assertEquals("3", loadAhead(allowed = late).run())
        }

    @Test
    fun aTooManyRequests_endsItForThisReader() =
        runTest {
            answer = { limited() }
            val ahead = loadAhead()
            assertNull(ahead.run())
            answer = { Result.success(Unit) }
            ahead.onSettled("3")
            assertNull(ahead.run())
            assertEquals(listOf("3"), requests.map { it.first })
        }

    @Test
    fun aPagesOwnTooManyRequests_endsItToo_evenDuringTheDelay() =
        runTest {
            val ahead = loadAhead()
            val result = async { ahead.run() }
            advanceTimeBy(1_000)
            ahead.onRateLimited()
            assertNull(result.await())
            assertEquals(emptyList<Pair<String, Long>>(), requests)
        }

    @Test
    fun anotherFailure_doesNotEndIt() =
        runTest {
            answer = { Result.failure(ReaderException(ReaderFailure.NETWORK)) }
            val ahead = loadAhead()
            assertNull(ahead.run())
            answer = { Result.success(Unit) }
            assertEquals("3", ahead.run())
        }

    @Test
    fun oneRequestAtATime() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            answer = {
                gate.await()
                Result.success(Unit)
            }
            val ahead = loadAhead()
            val first = async { ahead.run() }
            advanceTimeBy(2_001)
            ahead.onSettled("3")
            val second = async { ahead.run() }
            advanceTimeBy(5_000)
            assertEquals(listOf("3"), requests.map { it.first })
            gate.complete(Unit)
            runCurrent()
            assertEquals(listOf("3", "4"), requests.map { it.first })
            assertEquals(listOf("3", "4"), listOf(first.await(), second.await()))
        }

    @Test
    fun allowed_onUnmeteredNetworks_orWithAlsoOnMobileData() =
        runTest {
            suspend fun isAllowed(
                onMobileData: Boolean,
                unmetered: Boolean,
            ): Boolean {
                val network =
                    object : NetworkStatus {
                        override val unmetered = MutableStateFlow(unmetered)
                    }
                val prefs = MutableStateFlow(BackgroundFetchPrefs(enabled = false, onMobileData = onMobileData))
                return loadAheadAllowed(prefs, network).first()
            }
            assertEquals(true, isAllowed(onMobileData = false, unmetered = true))
            assertEquals(false, isAllowed(onMobileData = false, unmetered = false))
            assertEquals(true, isAllowed(onMobileData = true, unmetered = false))
        }
}
