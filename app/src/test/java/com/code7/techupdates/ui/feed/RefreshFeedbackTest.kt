package com.code7.techupdates.ui.feed

import com.code7.techupdates.ui.feedback.FeedbackEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RefreshFeedbackTest {
    @Test
    fun aPullWithAStoryTheListDidNotHave_isRefreshed() {
        assertEquals(FeedbackEvent.REFRESHED, refreshFeedback(setOf("1"), setOf("1", "2"), false, pulled = true))
        assertEquals(FeedbackEvent.REFRESHED, refreshFeedback(emptySet(), setOf("2"), false, pulled = true))
    }

    @Test
    fun nothingNew_aRetry_orAFirstLoad_isSilent() {
        assertEquals(null, refreshFeedback(setOf("1", "2"), setOf("2", "1"), false, pulled = true))
        assertEquals(null, refreshFeedback(setOf("1", "2"), setOf("1"), false, pulled = true))
        assertEquals(null, refreshFeedback(emptySet(), setOf("1"), false, pulled = false))
        assertEquals(null, refreshFeedback(null, setOf("1"), false, pulled = true))
    }

    @Test
    fun aFailure_isFailed_whateverTheListHolds() {
        assertEquals(FeedbackEvent.FAILED, refreshFeedback(setOf("1"), setOf("2"), true, pulled = true))
        assertEquals(FeedbackEvent.FAILED, refreshFeedback(null, emptySet(), true, pulled = false))
    }

    @Test
    fun aReplacedOrCancelledRequest_isNotReported_andNothingIsKeptForLater() =
        runTest(UnconfinedTestDispatcher()) {
            val report = RequestReport(backgroundScope)
            // Nobody listens: dropped.
            report.watch(listOf(CompletableDeferred(Unit))) { FeedbackEvent.FAILED }
            val heard = mutableListOf<FeedbackEvent>()
            backgroundScope.launch { report.feedback.toList(heard) }

            val replaced = Job()
            report.watch(listOf(replaced)) { FeedbackEvent.FAILED }
            val cancelled = Job()
            report.watch(listOf(cancelled)) { FeedbackEvent.FAILED }
            replaced.complete()
            cancelled.cancel()
            report.watch(listOf(CompletableDeferred(Unit))) { FeedbackEvent.REFRESHED }

            assertEquals(listOf(FeedbackEvent.REFRESHED), heard)
        }
}
