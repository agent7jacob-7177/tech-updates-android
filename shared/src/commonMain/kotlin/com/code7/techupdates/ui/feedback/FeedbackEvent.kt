package com.code7.techupdates.ui.feedback

/** What a vibration feels like (docs/SOUNDS_AND_SWIPE.md). */
enum class VibrationKind { LIGHT, SOFT }

/** [count] pulses of [kind], [gapMillis] apart. */
enum class Vibration(
    val kind: VibrationKind,
    val count: Int = 1,
    val gapMillis: Long = 0,
) {
    LIGHT(VibrationKind.LIGHT),
    SOFT(VibrationKind.SOFT),
    TWO_LIGHT(VibrationKind.LIGHT, count = 2, gapMillis = 90),
}

/** What the app answers with a sound and a vibration (the table in docs/SOUNDS_AND_SWIPE.md). */
enum class FeedbackEvent(
    /** The file in [SOUND_DIR]. */
    val soundFile: String,
    val vibration: Vibration,
) {
    SELECT("select.wav", Vibration.LIGHT),
    PAGE("page.wav", Vibration.LIGHT),
    SAVED("saved.wav", Vibration.SOFT),
    UNSAVED("unsaved.wav", Vibration.LIGHT),
    READ("read.wav", Vibration.SOFT),

    /** A swipe or pull passed the point where letting go acts. */
    TICK("tick.wav", Vibration.LIGHT),
    REFRESHED("refreshed.wav", Vibration.TWO_LIGHT),
    FAILED("failed.wav", Vibration.LIGHT),
    ;

    companion object {
        /** The folder of the sound files, as a Compose resource path. */
        const val SOUND_DIR = "files/sounds"

        /** Every distinct sound file. */
        val soundFiles: List<String> = entries.map { it.soundFile }.distinct()
    }
}
