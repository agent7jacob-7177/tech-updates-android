package com.code7.techupdates.ui.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.code7.techupdates.resources.Res
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIDevice
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UIUserInterfaceIdiomPad

/**
 * Sound through ambient audio (it follows the silent switch and mixes with other audio, never takes focus),
 * vibration through impact generators (iPads have none: nothing happens).
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class IosFeedbackOutput(
    private val scope: CoroutineScope,
) : FeedbackOutput {
    private val players = mutableMapOf<String, AVAudioPlayer>()
    private val light = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
    private val soft = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleSoft)
    private val hasHaptics = hasImpactHaptics()
    private val audio = Dispatchers.Default.limitedParallelism(1)

    init {
        if (hasHaptics) {
            light.prepare()
            soft.prepare()
        }
        scope.launch { load() }
    }

    /** Off the main thread: each prepared player waits for the audio session. */
    private suspend fun load() {
        withContext(audio) {
            runCatching { AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, error = null) }
        }
        FeedbackEvent.soundFiles.forEach { name ->
            try {
                players[name] = withContext(audio) { prepare(name) }
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") ignored: Exception,
            ) {
                // A sound that cannot be loaded is silent to the user.
            }
        }
    }

    private suspend fun prepare(name: String): AVAudioPlayer {
        val bytes = Res.readBytes("${FeedbackEvent.SOUND_DIR}/$name")
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        return AVAudioPlayer(data = data, error = null).also { it.prepareToPlay() }
    }

    /** One at a time on [audio]: starting a player can wait for the audio session too. */
    override fun playSound(file: String) {
        val player = players[file] ?: return
        scope.launch(audio) {
            player.currentTime = 0.0
            player.play()
        }
    }

    override fun vibrate(vibration: Vibration) {
        if (!hasHaptics) return
        val impact = IosHaptics.impactFor(vibration.kind)
        val generator = if (impact.soft) soft else light
        fire(generator, impact.intensity)
        if (vibration.count > 1) {
            scope.launch {
                repeat(vibration.count - 1) {
                    delay(vibration.gapMillis)
                    fire(generator, impact.intensity)
                }
            }
        }
    }

    private fun fire(
        generator: UIImpactFeedbackGenerator,
        intensity: Double,
    ) {
        generator.impactOccurredWithIntensity(intensity)
        generator.prepare()
    }

    override fun release() {
        players.values.forEach { it.stop() }
        players.clear()
    }
}

@Composable
internal actual fun rememberFeedbackOutput(): FeedbackOutput? {
    val scope = rememberCoroutineScope()
    return remember { IosFeedbackOutput(scope) }
}

@Composable
actual fun deviceHasHaptics(): Boolean = hasImpactHaptics()

private fun hasImpactHaptics(): Boolean = UIDevice.currentDevice.userInterfaceIdiom != UIUserInterfaceIdiomPad
