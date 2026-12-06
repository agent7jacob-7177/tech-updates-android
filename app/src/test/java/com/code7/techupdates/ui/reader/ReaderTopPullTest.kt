package com.code7.techupdates.ui.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for [TopPullConnection] (task 558). */
class ReaderTopPullTest {
    /** Threshold in px (same as TopPull.Threshold). */
    private val thresholdPx = 96f

    private fun makeConnection(
        enabled: Boolean = true,
        onRelease: () -> Unit = {},
    ): TopPullConnection {
        val state = TopPullState().also { it.startedAtTop = true }
        return TopPullConnection(
            state = state,
            thresholdPx = thresholdPx,
            enabled = { enabled },
            onRelease = onRelease,
            settle = { state.progress = 0f },
        )
    }

    @Test
    fun belowThreshold_noClose() =
        runBlocking {
            var closed = false
            val conn = makeConnection(onRelease = { closed = true })
            // Small downward drag while at the top
            conn.onPostScroll(Offset.Zero, Offset(0f, 20f), NestedScrollSource.UserInput)
            conn.onPreFling(Velocity.Zero)
            assertFalse("should not close below threshold", closed)
            assertTrue("progress should be reset", conn.state.progress <= 0f)
        }

    @Test
    fun pastThreshold_atTop_closesOnce() =
        runBlocking {
            var closeCount = 0
            val conn = makeConnection(onRelease = { closeCount++ })
            // Downward drag past the threshold (accounting for resistance factor)
            val delta = thresholdPx * 2f
            conn.onPostScroll(Offset.Zero, Offset(0f, delta), NestedScrollSource.UserInput)
            conn.onPreFling(Velocity.Zero)
            assertEquals("should close once", 1, closeCount)
            assertTrue("progress should be reset after release", conn.state.progress <= 0f)
        }

    @Test
    fun scrollNotAtTop_noPull() =
        runBlocking {
            var closed = false
            val state = TopPullState()
            state.startedAtTop = false
            val conn =
                TopPullConnection(
                    state = state,
                    thresholdPx = thresholdPx,
                    enabled = { true },
                    onRelease = { closed = true },
                    settle = { state.progress = 0f },
                )
            val delta = thresholdPx * 2f
            conn.onPostScroll(Offset.Zero, Offset(0f, delta), NestedScrollSource.UserInput)
            conn.onPreFling(Velocity.Zero)
            assertFalse("should not close when list not at top", closed)
        }

    @Test
    fun secondDragStartsFromZero() =
        runBlocking {
            var closeCount = 0
            val conn = makeConnection(onRelease = { closeCount++ })
            // First drag: past threshold
            val delta = thresholdPx * 2f
            conn.onPostScroll(Offset.Zero, Offset(0f, delta), NestedScrollSource.UserInput)
            conn.onPreFling(Velocity.Zero)
            assertEquals("should close once on first drag", 1, closeCount)
            // Second drag: starts from zero, below threshold
            conn.state.startedAtTop = true
            conn.onPostScroll(Offset.Zero, Offset(0f, 20f), NestedScrollSource.UserInput)
            conn.onPreFling(Velocity.Zero)
            assertEquals("should not close on second drag below threshold", 1, closeCount)
        }

    @Test
    fun fling_doesNotPull() =
        runBlocking {
            var closed = false
            val conn = makeConnection(onRelease = { closed = true })
            conn.state.startedAtTop = true
            // A fling (not user input) should not pull
            conn.onPostScroll(Offset.Zero, Offset(0f, thresholdPx * 2f), NestedScrollSource.Fling)
            conn.onPreFling(Velocity.Zero)
            assertFalse("fling should not pull", closed)
        }

    @Test
    fun onPreScroll_undoesPull() =
        runBlocking {
            val conn = makeConnection(onRelease = {})
            conn.state.startedAtTop = true
            // First, pull down a bit (below threshold)
            val pullDelta = thresholdPx * 0.5f
            conn.onPostScroll(Offset.Zero, Offset(0f, pullDelta), NestedScrollSource.UserInput)
            val progressAfterPull = conn.state.progress
            assertTrue("should have positive progress after pull", progressAfterPull > 0f)
            // Now drag back up (negative y) while progress > 0
            conn.onPreScroll(Offset(0f, -100f), NestedScrollSource.UserInput)
            assertTrue("progress should decrease", conn.state.progress < progressAfterPull)
        }

    @Test
    fun disabled_noPull() =
        runBlocking {
            var closed = false
            val conn = makeConnection(enabled = false, onRelease = { closed = true })
            conn.state.startedAtTop = true
            val delta = thresholdPx * 2f
            conn.onPostScroll(Offset.Zero, Offset(0f, delta), NestedScrollSource.UserInput)
            conn.onPreFling(Velocity.Zero)
            assertFalse("should not close when disabled", closed)
        }
}
