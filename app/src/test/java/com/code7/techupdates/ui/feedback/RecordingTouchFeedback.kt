package com.code7.techupdates.ui.feedback

/** Keeps every event, in order, for screen tests. */
class RecordingTouchFeedback : TouchFeedback {
    val events = mutableListOf<FeedbackEvent>()

    override fun play(event: FeedbackEvent) {
        events += event
    }
}
