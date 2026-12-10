package com.code7.techupdates.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.hot

private val TrackWidth = 3.dp
private val TrackHeight = 34.dp
private val TrackRadius = 2.dp

/** Share of the list's highest score, always within 0..1. */
internal fun heatFraction(
    points: Int,
    maxPoints: Int,
): Float = if (maxPoints <= 0) 0f else (points / maxPoints.toFloat()).coerceIn(0f, 1f)

/** Decorative bar that fills from the bottom: [fraction] (0..1) of the list's highest score. */
@Composable
fun HeatBar(
    fraction: Float,
    hot: Boolean,
) {
    val growth = rememberEntrance(tween(Motion.GROW_MILLIS, Motion.GROW_DELAY_MILLIS))
    val filled by rememberUpdatedState(fraction.coerceIn(0f, 1f))
    val color = with(MaterialTheme.colorScheme) { if (hot) this.hot else primary }
    Spacer(
        Modifier
            .size(TrackWidth, TrackHeight)
            .clip(RoundedCornerShape(TrackRadius))
            .background(MaterialTheme.colorScheme.outlineVariant)
            .drawBehind {
                val height = size.height * filled * growth.value
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0f, size.height - height),
                    size = Size(size.width, height),
                    cornerRadius = CornerRadius(TrackRadius.toPx()),
                )
            },
    )
}

@Preview
@Composable
private fun HeatBarPreview() {
    Code7Theme {
        Surface {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeatBar(fraction = 1f, hot = true)
                HeatBar(fraction = 0.6f, hot = true)
                HeatBar(fraction = 0.25f, hot = false)
            }
        }
    }
}
