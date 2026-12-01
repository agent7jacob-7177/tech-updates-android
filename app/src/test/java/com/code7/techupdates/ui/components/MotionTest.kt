package com.code7.techupdates.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MotionTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var reduceMotion: Boolean? = null

    private fun show(durationScale: Float) {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, durationScale)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            reduceMotion = rememberReduceMotion()
            Box(Modifier.riseIn(1)) { Box(Modifier.size(20.dp).testTag("row")) }
        }
    }

    private fun top() = compose.onNodeWithTag("row").getBoundsInRoot().top

    @Test
    fun animationsOn_rowRisesIntoPlace() {
        show(durationScale = 1f)
        assertEquals(false, reduceMotion)
        assertTrue("starts at ${top()}", top() > 13.dp)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(0f, top().value, 0.01f)
    }

    @Test
    fun animationsRemoved_rowIsInPlaceAtOnce() {
        show(durationScale = 0f)
        assertEquals(true, reduceMotion)
        assertEquals(0f, top().value, 0.01f)
    }
}
