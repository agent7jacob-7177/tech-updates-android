package com.code7.techupdates.ui.settings

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.Density
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
class DensityPreviewTest {
    @get:Rule
    val compose = createComposeRule()

    private var density by mutableStateOf(Density.COMFORTABLE)

    private fun show(durationScale: Float) {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, durationScale)
        compose.mainClock.autoAdvance = false
        compose.setContent { Code7Theme(dynamicColor = false) { DensityPreview(density) } }
    }

    private fun select(value: Density) {
        compose.runOnUiThread { density = value }
        // Delivers the state change to the composition; the clock stays still.
        compose.waitForIdle()
        repeat(FRAMES) { compose.mainClock.advanceTimeByFrame() }
    }

    private fun height() =
        compose
            .onNodeWithTag(DensityRows.TAG)
            .getBoundsInRoot()
            .height.value

    /** Three rows, each losing the difference above and below. */
    private val tightening =
        (DensityRows.ComfortablePadding - DensityRows.CompactPadding).value * 2 * DensityRows.ROWS

    @Test
    fun animationsOn_rowsTightenGradually_andLoosenAgain() {
        show(durationScale = 1f)
        val comfortable = height()
        select(Density.COMPACT)
        assertTrue("still moving at ${height()}", height() > comfortable - tightening + 1f)
        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertEquals(comfortable - tightening, height(), TOLERANCE)

        select(Density.COMFORTABLE)
        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertEquals(comfortable, height(), TOLERANCE)
    }

    @Test
    fun animationsRemoved_rowsJumpToTheirEndState() {
        show(durationScale = 0f)
        val comfortable = height()
        select(Density.COMPACT)
        assertEquals(comfortable - tightening, height(), TOLERANCE)
    }

    private companion object {
        const val FRAMES = 3
        const val SETTLE_MILLIS = 1_000L
        const val TOLERANCE = 0.6f
    }
}
