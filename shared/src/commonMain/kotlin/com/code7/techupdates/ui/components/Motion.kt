package com.code7.techupdates.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.Code7Theme

internal object Motion {
    const val STAGGER_MILLIS = 70
    const val RISE_MILLIS = 500
    const val GROW_MILLIS = 800
    const val GROW_DELAY_MILLIS = 200
    const val THUMB_MILLIS = 700

    /** Rows past the first screenful appear at once instead of after a long stagger. */
    const val MAX_RISING_ROWS = 10

    val RiseDistance = 14.dp
    val RiseEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    /** Slightly overshoots its target. */
    val ThumbEasing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)
}

/**
 * True when the system "remove animations" (Android) / "Reduce Motion" (iOS) setting is on, and in
 * previews: show end states at once.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val inPreview = LocalInspectionMode.current
    val systemReduceMotion = rememberSystemReduceMotion()
    return inPreview || systemReduceMotion
}

/** Fades and lifts a list row into place the first time it is shown, staggered by its [index]. */
fun Modifier.riseIn(index: Int): Modifier =
    composed {
        val progress =
            rememberEntrance(
                enabled = index < Motion.MAX_RISING_ROWS,
                spec = tween(Motion.RISE_MILLIS, index * Motion.STAGGER_MILLIS, Motion.RiseEasing),
            )
        graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * Motion.RiseDistance.toPx()
        }
    }

/**
 * Progress 0..1 of an animation that plays once: not again when the row scrolls back or the screen is
 * restored, and not at all under reduce-motion.
 */
@Composable
internal fun rememberEntrance(
    spec: AnimationSpec<Float>,
    enabled: Boolean = true,
): Animatable<Float, *> {
    val reduceMotion = rememberReduceMotion()
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played || reduceMotion || !enabled) 1f else 0f) }
    LaunchedEffect(progress) {
        played = true
        progress.animateTo(1f, spec)
    }
    return progress
}

@Preview
@Composable
private fun RiseInPreview() {
    Code7Theme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) {
                Box(
                    Modifier
                        .riseIn(it)
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                )
            }
        }
    }
}

/** The platform's "no animations" accessibility setting, read once per composition. */
@Composable
internal expect fun rememberSystemReduceMotion(): Boolean
