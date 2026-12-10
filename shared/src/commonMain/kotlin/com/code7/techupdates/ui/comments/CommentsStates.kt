package com.code7.techupdates.ui.comments

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_empty
import com.code7.techupdates.resources.comments_error_subtitle
import com.code7.techupdates.resources.comments_error_title
import com.code7.techupdates.resources.comments_loading
import com.code7.techupdates.resources.comments_open_on_hn
import com.code7.techupdates.resources.comments_retry
import com.code7.techupdates.resources.reader_loading
import com.code7.techupdates.ui.components.CountLine
import com.code7.techupdates.ui.components.rememberReduceMotion
import org.jetbrains.compose.resources.stringResource

/** Depth and line widths of the placeholder comments. */
private val SkeletonThread =
    listOf(
        0 to listOf(0.96f, 1f, 0.6f),
        1 to listOf(1f, 0.7f),
        2 to listOf(0.94f, 1f, 0.45f),
        0 to listOf(1f, 0.9f, 0.7f),
        1 to listOf(0.8f),
        0 to listOf(0.95f, 0.5f),
    )

/** Source line, title and meta line while the story itself is loading. */
@Composable
internal fun StoryHeaderSkeleton() {
    val label = stringResource(Res.string.reader_loading)
    val pulse = skeletonPulse()
    Column(
        Modifier
            .semantics { contentDescription = label }
            .graphicsLayer { alpha = pulse.value }
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        SkeletonBar(width = 0.35f, height = 10.dp)
        SkeletonBar(width = 0.94f, height = 16.dp)
        SkeletonBar(width = 0.55f, height = 16.dp)
        SkeletonBar(width = 0.5f, height = 10.dp)
    }
}

/** Placeholders shaped like the thread. */
@Composable
internal fun CommentsSkeleton() {
    val pulse = skeletonPulse()
    val colors = MaterialTheme.colorScheme
    CountLine(AnnotatedString(stringResource(Res.string.comments_loading)))
    ThreadDivider()
    Column(Modifier.graphicsLayer { alpha = pulse.value }) {
        SkeletonThread.forEach { (depth, lines) ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .rails(visualLevel(depth), colors)
                    .padding(start = commentIndent(depth), end = 16.dp, top = 11.dp, bottom = 11.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                SkeletonBar(width = 0.3f, height = 10.dp)
                lines.forEach { SkeletonBar(it, height = 11.dp) }
            }
        }
    }
}

/** The line between the count and the thread. */
@Composable
internal fun ThreadDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(6.dp))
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
private fun skeletonPulse(): State<Float> {
    if (rememberReduceMotion()) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition(label = "commentsSkeleton").animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 800), RepeatMode.Reverse),
        label = "commentsSkeletonAlpha",
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommentsError(actions: CommentsActions) {
    StateMessage(
        title = stringResource(Res.string.comments_error_title),
        message = stringResource(Res.string.comments_error_subtitle),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StateButton(stringResource(Res.string.comments_retry), actions.onRetry)
            StateButton(stringResource(Res.string.comments_open_on_hn), actions.onOpenOnHn)
        }
    }
}

@Composable
internal fun CommentsEmpty(actions: CommentsActions) {
    StateMessage(title = stringResource(Res.string.comments_empty)) {
        StateButton(stringResource(Res.string.comments_open_on_hn), actions.onOpenOnHn)
    }
}

/** Closes the thread: the way to the discussion on Hacker News. */
@Composable
internal fun ThreadEnd(actions: CommentsActions) {
    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        StateButton(stringResource(Res.string.comments_open_on_hn), actions.onOpenOnHn)
    }
}

/** Flat full-width block with a title, an explanation and buttons. */
@Composable
private fun StateMessage(
    title: String,
    message: String? = null,
    buttons: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    HorizontalDivider(color = colors.outlineVariant)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        if (message != null) {
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        buttons()
    }
}

@Composable
private fun StateButton(
    label: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
    ) {
        Text(label)
    }
}
