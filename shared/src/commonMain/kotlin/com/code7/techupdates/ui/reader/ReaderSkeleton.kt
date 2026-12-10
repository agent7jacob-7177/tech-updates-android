package com.code7.techupdates.ui.reader

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_loading
import com.code7.techupdates.ui.components.rememberReduceMotion
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.stringResource

private val HeadlineWidths = listOf(0.92f, 0.6f)
private val LineWidths = listOf(0.96f, 1f, 0.88f, 1f, 0.72f, 0f, 1f, 0.94f, 1f, 0.6f)

/** Title and byline while the story itself is loading. */
@Composable
internal fun HeaderSkeleton() {
    val label = stringResource(Res.string.reader_loading)
    Column(
        Modifier.semantics { contentDescription = label }.alpha(skeletonAlpha()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HeadlineWidths.forEach { SkeletonBar(it, height = 20.dp) }
        SkeletonBar(width = 0.55f, height = 10.dp)
    }
    HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/** JS `.skel-lines` while the article loads: bars on the body's line grid. */
@Composable
internal fun ArticleSkeleton() {
    Column(Modifier.alpha(skeletonAlpha()), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        LineWidths.forEach { if (it == 0f) Spacer(Modifier.height(2.dp)) else SkeletonBar(it, height = 12.dp) }
    }
}

@Composable
private fun SkeletonBar(
    width: Float,
    height: Dp,
) {
    Box(
        Modifier
            .fillMaxWidth(width)
            .height(height)
            .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp)),
    )
}

/** Pulses, or stays still under reduce-motion. */
@Composable
private fun skeletonAlpha(): Float {
    if (rememberReduceMotion()) return 1f
    val transition = rememberInfiniteTransition(label = "readerSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "readerSkeletonAlpha",
    )
    return alpha
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun ArticleSkeletonPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Column(Modifier.padding(16.dp)) {
                HeaderSkeleton()
                ArticleSkeleton()
            }
        }
    }
}
