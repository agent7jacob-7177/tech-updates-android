package com.code7.techupdates.ui.feedback

import kotlin.test.Test
import kotlin.test.assertEquals

class IosHapticsTest {
    @Test
    fun theTunedImpacts() {
        assertEquals(IosHaptics.Impact(soft = false, intensity = 0.4), IosHaptics.impactFor(VibrationKind.LIGHT))
        assertEquals(IosHaptics.Impact(soft = true, intensity = 0.5), IosHaptics.impactFor(VibrationKind.SOFT))
    }
}
