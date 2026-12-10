package com.code7.techupdates.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.swipe_mark_read
import com.code7.techupdates.resources.swipe_read_later
import com.code7.techupdates.resources.swipe_remove_later
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.performCustomAction
import com.code7.techupdates.uitest.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.sign

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwipeActionsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule(effectContext = SystemMotion)

    private val swipes = mutableListOf<String>()
    private val haptics = mutableListOf<HapticFeedbackType>()
    private var saved by mutableStateOf(false)

    private fun show(
        durationScale: Float = 1f,
        withStart: Boolean = true,
    ) {
        SystemMotion.scaleFactor = durationScale
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, durationScale)
        val feedback =
            object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    haptics += hapticFeedbackType
                }
            }
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalHapticFeedback provides feedback) {
                    SwipeActions(
                        onSwipeStart = {
                            swipes += "start"
                            saved = !saved
                        },
                        onSwipeEnd = { swipes += "end" },
                        startAction = if (withStart) laterSwipeAction(saved) else null,
                        endAction = readSwipeAction(),
                        modifier = Modifier.testTag(BOX),
                    ) {
                        val actions = LocalRowActions.current
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .testTag(ROW)
                                .semantics { customActions = actions },
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun left() =
        compose
            .onNodeWithTag(ROW)
            .getBoundsInRoot()
            .left.value

    private fun labels() =
        compose
            .onNodeWithTag(ROW)
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
            .map { it.label }

    /** Drags by [share] of the width and keeps the finger down. */
    private fun dragBy(share: Float) =
        compose.onNodeWithTag(ROW).performTouchInput {
            down(center)
            moveBy(Offset(viewConfiguration.touchSlop * sign(share), 0f))
            moveBy(Offset(width * share, 0f))
        }

    /** Lets go after holding still, so that no fling is left. */
    private fun letGo() =
        compose.onNodeWithTag(ROW).performTouchInput {
            advanceEventTime(HOLD_MILLIS)
            up()
        }

    @Test
    fun swipeRight_performsTheStartAction_once_andTheRowReturns() {
        show()
        compose.onNodeWithTag(ROW).performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(listOf("start"), swipes)
        assertEquals(0f, left(), 0.01f)
    }

    @Test
    fun swipeLeft_performsTheEndAction_once_andTheRowReturns() {
        show()
        compose.onNodeWithTag(ROW).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf("end"), swipes)
        assertEquals(0f, left(), 0.01f)
    }

    @Test
    fun theSameRow_canBeSwipedAgain() {
        show()
        repeat(2) {
            compose.onNodeWithTag(ROW).performTouchInput { swipeRight() }
            compose.waitForIdle()
        }
        assertEquals(listOf("start", "start"), swipes)
    }

    @Test
    fun withoutAnAction_thatDirectionIsOff() {
        show(withStart = false)
        compose.onNodeWithTag(ROW).performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), swipes)
        assertEquals(listOf(string(Res.string.swipe_mark_read)), labels())
    }

    @Test
    fun crossingTheThreshold_ticksOnce_andLettingGoPerformsTheAction() {
        show()
        dragBy(BELOW)
        compose.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics)

        compose.onNodeWithTag(ROW).performTouchInput {
            moveBy(Offset(width * (ABOVE - BELOW), 0f))
        }
        compose.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.GestureThresholdActivate), haptics)
        assertEquals(emptyList<String>(), swipes)

        letGo()
        compose.waitForIdle()
        assertEquals(listOf("start"), swipes)
        assertEquals(1, haptics.size)
    }

    @Test
    fun lettingGoBeforeTheThreshold_doesNothing() {
        show()
        dragBy(-BELOW)
        letGo()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), swipes)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
        assertEquals(0f, left(), 0.01f)
    }

    @Test
    fun background_keepsItsLabelUntilTheRowIsBack() {
        show()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(ROW).performTouchInput { swipeRight() }
        while (swipes.isEmpty()) compose.mainClock.advanceTimeByFrame()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        assertTrue("still away at ${left()}", left() > 0f)
        assertTrue(saved)
        assertEquals(string(Res.string.swipe_remove_later), labels().first())
        compose.onNodeWithText(string(Res.string.swipe_remove_later)).assertDoesNotExist()
    }

    @Test
    fun accessibilityActions_performTheSwipes_andFollowTheState() {
        show()
        assertEquals(listOf(string(Res.string.swipe_read_later), string(Res.string.swipe_mark_read)), labels())
        compose.performCustomAction(compose.onNodeWithTag(ROW), string(Res.string.swipe_read_later))
        compose.performCustomAction(compose.onNodeWithTag(ROW), string(Res.string.swipe_mark_read))
        assertEquals(listOf("start", "end"), swipes)
        assertEquals(listOf(string(Res.string.swipe_remove_later), string(Res.string.swipe_mark_read)), labels())
        compose.onNodeWithTag(ROW).assertIsDisplayed()
    }

    private fun framesUntilBack(durationScale: Float): Int {
        show(durationScale)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(ROW).performTouchInput { swipeRight() }
        while (swipes.isEmpty()) compose.mainClock.advanceTimeByFrame()
        var frames = 0
        while (left() != 0f && frames < MAX_FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            frames++
        }
        assertFalse("never came back", frames == MAX_FRAMES)
        return frames
    }

    @Test
    fun animationsOn_theRowTakesTimeToReturn() {
        val frames = framesUntilBack(durationScale = 1f)
        assertTrue("$frames frames", frames > JUMP_FRAMES)
    }

    @Test
    fun animationsRemoved_theRowJumpsBack() {
        val frames = framesUntilBack(durationScale = 0f)
        assertTrue("$frames frames", frames <= JUMP_FRAMES)
    }

    private companion object {
        const val BOX = "box"
        const val ROW = "row"
        const val BELOW = Swipe.THRESHOLD - 0.05f
        const val ABOVE = Swipe.THRESHOLD + 0.05f
        const val HOLD_MILLIS = 500L
        const val MAX_FRAMES = 200

        /** The snap itself plus the frames that show it. */
        const val JUMP_FRAMES = 3
    }

    /** The system animation scale, as the window's recomposer gives it to animations. */
    private object SystemMotion : MotionDurationScale {
        override var scaleFactor = 1f
    }
}
