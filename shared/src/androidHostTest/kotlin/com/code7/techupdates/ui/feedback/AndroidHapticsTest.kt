package com.code7.techupdates.ui.feedback

import android.media.AudioManager
import android.view.HapticFeedbackConstants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AndroidHapticsTest {
    private fun light(sdk: Int) = AndroidHaptics.constantFor(VibrationKind.LIGHT, sdk)

    @Test
    fun lightIsTheSegmentTickFrom34() {
        assertEquals(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK, light(34))
        assertEquals(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK, light(36))
    }

    @Test
    fun lightIsTheTextHandleMoveFrom27To33() {
        assertEquals(HapticFeedbackConstants.TEXT_HANDLE_MOVE, light(33))
        assertEquals(HapticFeedbackConstants.TEXT_HANDLE_MOVE, light(27))
    }

    @Test
    fun lightIsTheClockTickBelow27() {
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, light(26))
    }

    @Test
    fun softIsTheClockTickAtEveryLevel() {
        listOf(26, 27, 33, 34, 36).forEach {
            assertEquals(HapticFeedbackConstants.CLOCK_TICK, AndroidHaptics.constantFor(VibrationKind.SOFT, it), "$it")
        }
    }

    @Test
    fun noStrongEffectIsEverUsed() {
        val strong =
            setOf(
                HapticFeedbackConstants.LONG_PRESS,
                HapticFeedbackConstants.CONFIRM,
                HapticFeedbackConstants.REJECT,
            )
        for (sdk in 26..36) {
            for (kind in VibrationKind.entries) {
                assertFalse(AndroidHaptics.constantFor(kind, sdk) in strong, "$kind $sdk")
            }
        }
    }

    private class Bank : SoundBank {
        val played = mutableListOf<String>()

        override fun play(file: String) {
            played += file
        }
    }

    @Test
    fun soundPlaysOnlyWhenTheRingerIsNormal() {
        val bank = Bank()
        var mode = AudioManager.RINGER_MODE_NORMAL
        val gated = RingerGatedSounds(bank) { mode }
        gated.play("tick.wav")
        mode = AudioManager.RINGER_MODE_SILENT
        gated.play("select.wav")
        mode = AudioManager.RINGER_MODE_VIBRATE
        gated.play("right.wav")
        assertEquals(listOf("tick.wav"), bank.played)
    }
}
