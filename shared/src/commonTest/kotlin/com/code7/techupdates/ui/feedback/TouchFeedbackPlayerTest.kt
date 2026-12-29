package com.code7.techupdates.ui.feedback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TouchFeedbackPlayerTest {
    private class Recorder : FeedbackOutput {
        val sounds = mutableListOf<String>()
        val vibrations = mutableListOf<Vibration>()

        override fun playSound(file: String) {
            sounds += file
        }

        override fun vibrate(vibration: Vibration) {
            vibrations += vibration
        }

        override fun release() = Unit
    }

    private var now = 1_000L
    private val switches =
        FeedbackSwitches().apply {
            sounds = true
            vibration = true
        }
    private val out = Recorder()
    private val limits = FeedbackRateLimits { now }
    private val feedback = SwitchedTouchFeedback(out, limits, switches)

    @Test
    fun limitsAreTheContractsNumbers() {
        assertEquals(60L, FeedbackRateLimits.TICK_SOUND_GAP)
        assertEquals(120L, FeedbackRateLimits.TICK_VIBRATION_GAP)
        assertEquals(40L, FeedbackRateLimits.SAME_EVENT_GAP)
    }

    @Test
    fun theContractsFilesAndVibrations() {
        assertEquals(
            listOf(
                "SELECT select.wav LIGHT",
                "PAGE page.wav LIGHT",
                "SAVED saved.wav SOFT",
                "UNSAVED unsaved.wav LIGHT",
                "READ read.wav SOFT",
                "TICK tick.wav LIGHT",
                "REFRESHED refreshed.wav TWO_LIGHT",
                "FAILED failed.wav LIGHT",
            ),
            FeedbackEvent.entries.map { "${it.name} ${it.soundFile} ${it.vibration.name}" },
        )
    }

    @Test
    fun everyEventPlaysItsSoundAndVibration() {
        FeedbackEvent.entries.forEach { event ->
            now += 1_000
            out.sounds.clear()
            out.vibrations.clear()
            feedback.play(event)
            assertEquals(listOf(event.soundFile), out.sounds, event.name)
            assertEquals(listOf(event.vibration), out.vibrations, event.name)
        }
    }

    @Test
    fun tickSoundEvery60MsButVibrationOnlyEvery120Ms() {
        val heard = mutableListOf<Long>()
        val felt = mutableListOf<Long>()
        repeat(13) { step ->
            now = 1_000L + step * 30L
            val sounds = out.sounds.size
            val vibrations = out.vibrations.size
            feedback.play(FeedbackEvent.TICK)
            if (out.sounds.size > sounds) heard += now
            if (out.vibrations.size > vibrations) felt += now
        }
        assertEquals(listOf(1_000L, 1_060L, 1_120L, 1_180L, 1_240L, 1_300L, 1_360L), heard)
        assertEquals(listOf(1_000L, 1_120L, 1_240L, 1_360L), felt)
    }

    @Test
    fun vibrationEdgeIs119Refused120Allowed() {
        feedback.play(FeedbackEvent.TICK)
        now += 119
        feedback.play(FeedbackEvent.TICK)
        assertEquals(1, out.vibrations.size)
        now += 1
        feedback.play(FeedbackEvent.TICK)
        assertEquals(2, out.vibrations.size)
    }

    @Test
    fun otherEventsOncePer40MsForBoth() {
        feedback.play(FeedbackEvent.SELECT)
        now += 39
        feedback.play(FeedbackEvent.SELECT)
        assertEquals(1, out.sounds.size)
        assertEquals(1, out.vibrations.size)
        now += 1
        feedback.play(FeedbackEvent.SELECT)
        assertEquals(2, out.sounds.size)
        assertEquals(2, out.vibrations.size)
    }

    @Test
    fun differentEventsDoNotLimitEachOther() {
        assertTrue(limits.allowSound(FeedbackEvent.SELECT))
        assertTrue(limits.allowSound(FeedbackEvent.TICK))
        assertTrue(limits.allowVibration(FeedbackEvent.SAVED))
        assertFalse(limits.allowSound(FeedbackEvent.SELECT))
    }

    @Test
    fun soundsOffKeepsOnlyTheVibration() {
        switches.sounds = false
        feedback.play(FeedbackEvent.SELECT)
        assertEquals(emptyList(), out.sounds)
        assertEquals(listOf(Vibration.LIGHT), out.vibrations)
    }

    @Test
    fun vibrationOffKeepsOnlyTheSound() {
        switches.vibration = false
        feedback.play(FeedbackEvent.SELECT)
        assertEquals(listOf("select.wav"), out.sounds)
        assertEquals(emptyList(), out.vibrations)
    }

    @Test
    fun bothOffIsSilent() {
        switches.sounds = false
        switches.vibration = false
        feedback.play(FeedbackEvent.REFRESHED)
        assertEquals(emptyList(), out.sounds)
        assertEquals(emptyList(), out.vibrations)
    }

    @Test
    fun switchesAreReadAtEveryPlay() {
        switches.sounds = false
        feedback.play(FeedbackEvent.SELECT)
        switches.sounds = true
        now += 40
        feedback.play(FeedbackEvent.SELECT)
        assertEquals(listOf("select.wav"), out.sounds)
        assertEquals(2, out.vibrations.size)
    }

    @Test
    fun nothingPlaysBeforeTheStoredSwitchesAreRead() {
        val fresh = SwitchedTouchFeedback(out, limits, FeedbackSwitches())
        fresh.play(FeedbackEvent.SELECT)
        assertEquals(emptyList(), out.sounds)
        assertEquals(emptyList(), out.vibrations)
    }
}
