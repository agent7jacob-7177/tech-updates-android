package com.code7.techupdates.ui.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.local.FeedbackPrefs
import kotlinx.coroutines.flow.Flow
import kotlin.time.TimeSource

/** What a platform does for a sound and a vibration; the switches and limits are applied before it. */
interface FeedbackOutput {
    /** Plays [file] (a name from [FeedbackEvent.soundFile]) if it is loaded; drops it if not. */
    fun playSound(file: String)

    fun vibrate(vibration: Vibration)

    /** Frees the players; called when [ProvideTouchFeedback] leaves the composition. */
    fun release()
}

/**
 * The limits of docs/SOUNDS_AND_SWIPE.md. Sound: [FeedbackEvent.TICK] every 60 ms at most, any other event once
 * per 40 ms.
 * Vibration: [FeedbackEvent.TICK] every 120 ms at most (scrolling must never buzz), any other event once per 40 ms.
 * A refused event is dropped, never queued; sound and vibration are counted apart.
 */
class FeedbackRateLimits(
    private val nowMillis: () -> Long,
) {
    private val lastSound = mutableMapOf<FeedbackEvent, Long>()
    private val lastVibration = mutableMapOf<FeedbackEvent, Long>()

    /** True, and counted, when the sound of [event] may play now. */
    fun allowSound(event: FeedbackEvent): Boolean = allow(lastSound, event, soundGap(event))

    /** True, and counted, when the vibration of [event] may run now. */
    fun allowVibration(event: FeedbackEvent): Boolean = allow(lastVibration, event, vibrationGap(event))

    private fun allow(
        last: MutableMap<FeedbackEvent, Long>,
        event: FeedbackEvent,
        gap: Long,
    ): Boolean {
        val now = nowMillis()
        val before = last[event]
        if (before != null && now - before < gap) return false
        last[event] = now
        return true
    }

    private fun soundGap(event: FeedbackEvent) = if (event == FeedbackEvent.TICK) TICK_SOUND_GAP else SAME_EVENT_GAP

    private fun vibrationGap(event: FeedbackEvent) =
        if (event == FeedbackEvent.TICK) TICK_VIBRATION_GAP else SAME_EVENT_GAP

    companion object {
        const val TICK_SOUND_GAP = 60L
        const val TICK_VIBRATION_GAP = 120L
        const val SAME_EVENT_GAP = 40L

        /** Limits on the monotonic clock. */
        fun monotonic(): FeedbackRateLimits {
            val start = TimeSource.Monotonic.markNow()
            return FeedbackRateLimits { start.elapsedNow().inWholeMilliseconds }
        }
    }
}

/** The [TouchFeedback] that obeys the two switches and the limits, then hands over to [output]. */
class SwitchedTouchFeedback(
    private val output: FeedbackOutput,
    private val limits: FeedbackRateLimits,
    private val switches: FeedbackSwitches,
) : TouchFeedback {
    override fun play(event: FeedbackEvent) {
        val sound = switches.sounds && limits.allowSound(event)
        val vibration = switches.vibration && limits.allowVibration(event)
        if (sound) output.playSound(event.soundFile)
        if (vibration) output.vibrate(event.vibration)
    }
}

/** The two switches of Settings, as the player sees them. Off until the stored values are read. */
class FeedbackSwitches {
    var sounds = false
    var vibration = false
}

/**
 * Lets Settings apply a switch at once, so the SELECT of switching on is heard before the stored value comes back
 * through the flow. A screen without [ProvideTouchFeedback] gets a copy nobody reads.
 */
val LocalFeedbackSwitches = staticCompositionLocalOf { FeedbackSwitches() }

/** The platform's [FeedbackOutput], or null when it has none; released with the composition. */
@Composable
internal expect fun rememberFeedbackOutput(): FeedbackOutput?

/** False on a device that cannot vibrate (such as an iPad): Settings hides the Vibration switch there. */
@Composable
expect fun deviceHasHaptics(): Boolean

/**
 * Provides [LocalTouchFeedback] to [content]: the platform's player ([output]), switched by the stored
 * "Sounds" and "Vibration" ([prefs]). The players load off the main thread and a failure is silent; they are
 * released when this leaves.
 */
@Composable
fun ProvideTouchFeedback(
    prefs: Flow<FeedbackPrefs> = AppGraph.container.settings.feedback,
    output: FeedbackOutput? = rememberFeedbackOutput(),
    content: @Composable () -> Unit,
) {
    val switches = remember { FeedbackSwitches() }
    LaunchedEffect(prefs) {
        prefs.collect {
            switches.sounds = it.sounds
            switches.vibration = it.vibration
        }
    }
    val feedback =
        remember(output) {
            output?.let { SwitchedTouchFeedback(it, FeedbackRateLimits.monotonic(), switches) } ?: TouchFeedback.None
        }
    DisposableEffect(output) { onDispose { output?.release() } }
    CompositionLocalProvider(
        LocalTouchFeedback provides feedback,
        LocalFeedbackSwitches provides switches,
        content = content,
    )
}
