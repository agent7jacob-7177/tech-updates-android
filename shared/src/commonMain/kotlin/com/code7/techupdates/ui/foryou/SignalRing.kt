package com.code7.techupdates.ui.foryou

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.techupdates.recommender.Ranking
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.for_you_ring_progress
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.ui.components.Motion
import com.code7.techupdates.ui.components.rememberEntrance
import com.code7.techupdates.ui.theme.metaStrong
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val RingSize = 48.dp

private object Ring {
    /** The design draws it in a 44-unit box: radius 18, stroke 4. */
    const val RADIUS = 18f / 44f
    const val STROKE = 4f / 44f
    const val START_ANGLE = -90f
    const val FULL_ANGLE = 360f
    const val ARC_MILLIS = 1_200
    const val ARC_DELAY_MILLIS = 400
}

/** Progress toward the first ranking; full, with a check, once it is on. */
@Composable
internal fun SignalRing(
    insights: Insights,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val target = if (insights.isReady) 1f else insights.progress.toFloat() / Ranking.MIN_SIGNALS
    val sweep = rememberEntrance(tween(Ring.ARC_MILLIS, Ring.ARC_DELAY_MILLIS, Motion.RiseEasing))
    val semantics =
        if (insights.isReady) {
            Modifier
        } else {
            Modifier.semantics(mergeDescendants = true) { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }
        }
    Box(
        modifier
            .then(semantics)
            .size(RingSize)
            .drawBehind {
                drawRing(colors.outlineVariant, 1f)
                drawRing(colors.primary, target * sweep.value)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (insights.isReady) {
            Icon(
                painterResource(Res.drawable.ic_check),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Text(
                stringResource(Res.string.for_you_ring_progress, insights.progress, Ranking.MIN_SIGNALS),
                style = MaterialTheme.typography.metaStrong,
                // The note beside it says the same in words.
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

private fun DrawScope.drawRing(
    color: Color,
    fraction: Float,
) {
    if (fraction <= 0f) return
    val radius = size.minDimension * Ring.RADIUS
    drawArc(
        color = color,
        startAngle = Ring.START_ANGLE,
        sweepAngle = Ring.FULL_ANGLE * fraction,
        useCenter = false,
        topLeft = center - Offset(radius, radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(size.minDimension * Ring.STROKE, cap = StrokeCap.Round),
    )
}
