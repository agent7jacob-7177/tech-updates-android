package com.code7.techupdates.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.TouchFeedback

/** What one reader has already played for its pages. Saved, so neither a rotation nor a restore plays it again. */
internal class PlayedSounds(
    var article: String? = null,
    val failed: MutableSet<String> = mutableSetOf(),
) {
    companion object {
        val Saver: Saver<PlayedSounds, Any> =
            listSaver(
                save = { listOf(it.article.orEmpty()) + it.failed },
                restore = { PlayedSounds(it.first().ifEmpty { null }, it.drop(1).toMutableSet()) },
            )
    }
}

/** The sounds of the article in view (docs/SOUNDS_AND_SWIPE.md, section 1). */
@Stable
internal class ReaderSounds(
    private val played: PlayedSounds,
    private val feedback: TouchFeedback,
) {
    /** The reader opened from a list on [storyId], or a swipe settled there. */
    fun onArticle(storyId: String) {
        if (played.article == storyId) return
        played.article = storyId
        feedback.play(FeedbackEvent.PAGE)
    }

    /** The article in view has no text. Once per page; a failed Retry is told by the page itself. */
    fun onNoText(storyId: String) {
        if (played.failed.add(storyId)) feedback.play(FeedbackEvent.FAILED)
    }
}

@Composable
internal fun rememberReaderSounds(): ReaderSounds {
    val played = rememberSaveable(saver = PlayedSounds.Saver) { PlayedSounds() }
    val feedback = LocalTouchFeedback.current
    return remember(played, feedback) { ReaderSounds(played, feedback) }
}
