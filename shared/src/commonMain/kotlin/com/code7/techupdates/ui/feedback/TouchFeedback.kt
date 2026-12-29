package com.code7.techupdates.ui.feedback

import androidx.compose.runtime.staticCompositionLocalOf

/** Answers what the user does with a sound and a vibration. Screens call it, view models never do. */
fun interface TouchFeedback {
    fun play(event: FeedbackEvent)

    companion object {
        /** Does nothing (previews, tests). */
        val None = TouchFeedback { }
    }
}

val LocalTouchFeedback = staticCompositionLocalOf<TouchFeedback> { TouchFeedback.None }
