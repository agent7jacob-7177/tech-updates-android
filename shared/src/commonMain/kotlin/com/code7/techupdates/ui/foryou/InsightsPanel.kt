package com.code7.techupdates.ui.foryou

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.recommender.Ranking
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.for_you_cancel
import com.code7.techupdates.resources.for_you_learned_on_device
import com.code7.techupdates.resources.for_you_progress
import com.code7.techupdates.resources.for_you_ready_title
import com.code7.techupdates.resources.for_you_reset
import com.code7.techupdates.resources.for_you_reset_confirm
import com.code7.techupdates.resources.for_you_still_learning
import com.code7.techupdates.resources.for_you_teach_summary
import com.code7.techupdates.resources.for_you_teach_title
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.MonoFamily
import com.code7.techupdates.ui.theme.PreviewUiMode
import com.code7.techupdates.ui.theme.meta
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val PanelShape = RoundedCornerShape(16.dp)
private val ChipShape = RoundedCornerShape(7.dp)
private val PanelPadding = 14.dp
private val TouchSize = 48.dp

private object Wash {
    const val ALPHA = 0.16f
    const val END = 0.6f
}

/** The tinted end of the panel's background. */
internal fun ColorScheme.panelTint(): Color = primary.copy(alpha = Wash.ALPHA).compositeOver(surfaceContainerLow)

/** What the on-device model has learned so far (JS `renderInsights(ready)`). */
@Composable
fun InsightsPanel(
    insights: Insights,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val wash = Brush.linearGradient(0f to colors.panelTint(), Wash.END to colors.surfaceContainerLow)
    Column(
        modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(wash)
            .border(1.dp, colors.outlineVariant, PanelShape),
    ) {
        Row {
            SignalRing(insights, Modifier.padding(start = PanelPadding, top = PanelPadding))
            Summary(
                insights,
                Modifier
                    .weight(1f)
                    .heightIn(min = RingSize + PanelPadding)
                    .padding(start = 12.dp, top = PanelPadding),
            )
            if (insights.isReady) {
                ResetButton(
                    onReset,
                    Modifier.testTag("foryou-reset"),
                )
            } else {
                Spacer(Modifier.width(PanelPadding))
            }
        }
        Details(insights, Modifier.padding(PanelPadding))
    }
}

@Composable
private fun Summary(
    insights: Insights,
    modifier: Modifier,
) {
    val title: String
    val note: AnnotatedString
    if (insights.isReady) {
        val count = insights.positives
        title = stringResource(Res.string.for_you_ready_title)
        note =
            boldNumber(
                pluralStringResource(Res.plurals.for_you_learned_on_device, count, count.toString()),
                count.toString(),
                SpanStyle(fontFamily = MonoFamily, fontWeight = FontWeight.SemiBold),
            )
    } else {
        title = stringResource(Res.string.for_you_teach_title)
        note = AnnotatedString(stringResource(Res.string.for_you_progress, insights.progress, Ranking.MIN_SIGNALS))
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Note(note)
    }
}

/** Below the summary: the learned interests, or what to do to get some. */
@Composable
private fun Details(
    insights: Insights,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        when {
            !insights.isReady -> Note(AnnotatedString(stringResource(Res.string.for_you_teach_summary)))
            insights.interests.isEmpty() -> Note(AnnotatedString(stringResource(Res.string.for_you_still_learning)))
            else -> InterestChips(insights.interests)
        }
    }
}

@Composable
private fun Note(text: AnnotatedString) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A full touch target in the panel's corner. */
@Composable
private fun ResetButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .sizeIn(minWidth = TouchSize, minHeight = TouchSize)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 12.dp, top = PanelPadding, end = PanelPadding),
        contentAlignment = Alignment.TopEnd,
    ) {
        Text(
            stringResource(Res.string.for_you_reset),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** One row; more interests than fit scroll sideways. */
@Composable
private fun InterestChips(interests: List<String>) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        interests.forEach { label ->
            Text(
                label,
                style = MaterialTheme.typography.meta,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainer, ChipShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/** JS `confirm("Forget what the model has learned? …")`. */
@Composable
internal fun ResetLearningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(Res.string.for_you_reset_confirm)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Res.string.for_you_reset)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.for_you_cancel)) } },
    )
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun InsightsPanelPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InsightsPanel(Insights(isReady = false, positives = 1, interests = emptyList()), onReset = {})
                InsightsPanel(
                    Insights(isReady = true, positives = 12, interests = listOf("AI", "openai.com", "Space")),
                    onReset = {},
                )
            }
        }
    }
}
