package com.code7.techupdates.ui.settings

import androidx.compose.runtime.Composable
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback

/** [onChange] for a switch of Settings: every toggle is a new value, so it plays SELECT. */
@Composable
internal fun selecting(onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val feedback = LocalTouchFeedback.current
    return { value ->
        feedback.play(FeedbackEvent.SELECT)
        onChange(value)
    }
}
