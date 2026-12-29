package com.code7.techupdates.ui.feedback

import android.view.HapticFeedbackConstants

/**
 * Every Android vibration constant in one place, for tuning on the device (docs/SOUNDS_AND_SWIPE.md): very subtle,
 * when in doubt weaker. Never LONG_PRESS, CONFIRM or REJECT.
 */
internal object AndroidHaptics {
    private const val API_SEGMENT_TICKS = 34
    private const val API_TEXT_HANDLE_MOVE = 27

    /** The `performHapticFeedback` constant for [kind] on API level [sdk]. */
    fun constantFor(
        kind: VibrationKind,
        sdk: Int,
    ): Int =
        when (kind) {
            VibrationKind.LIGHT -> {
                when {
                    sdk >= API_SEGMENT_TICKS -> HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                    sdk >= API_TEXT_HANDLE_MOVE -> HapticFeedbackConstants.TEXT_HANDLE_MOVE
                    else -> HapticFeedbackConstants.CLOCK_TICK
                }
            }

            VibrationKind.SOFT -> {
                HapticFeedbackConstants.CLOCK_TICK
            }
        }
}
