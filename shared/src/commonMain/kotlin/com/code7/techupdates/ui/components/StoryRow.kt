package com.code7.techupdates.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_comments
import com.code7.techupdates.resources.card_points
import com.code7.techupdates.resources.card_read_later
import com.code7.techupdates.resources.card_remove_later
import com.code7.techupdates.resources.ic_bookmark
import com.code7.techupdates.resources.ic_bookmark_filled
import com.code7.techupdates.resources.ic_chat
import com.code7.techupdates.resources.story_row_description
import com.code7.techupdates.resources.story_row_open
import com.code7.techupdates.resources.story_row_open_comments
import com.code7.techupdates.resources.story_row_points
import com.code7.techupdates.resources.story_row_why
import com.code7.techupdates.resources.story_row_why_mark
import com.code7.techupdates.resources.story_row_why_separator
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.InterFamily
import com.code7.techupdates.ui.theme.LocalDensityMode
import com.code7.techupdates.ui.theme.PreviewUiMode
import com.code7.techupdates.ui.theme.hot
import com.code7.techupdates.ui.theme.meta
import com.code7.techupdates.ui.theme.metaStrong
import com.code7.techupdates.ui.theme.rank
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val TouchSize = 48.dp

private object RowText {
    const val RANK_DIGITS = 2
    const val COMFORTABLE_TITLE_LINES = 2
}

/**
 * One story in a list (port of JS `card(h)`): flat, with a divider below. [rank] (1-based) adds the
 * rank column, whose heat bar shows the story's share of [maxPoints], the highest score in the list.
 * [testId] names the row for UI automation; its buttons are `<testId>-save` and `<testId>-comments`.
 */
@Composable
fun StoryRow(
    card: StoryCardUi,
    nowEpochSec: Long,
    onOpen: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleLater: () -> Unit,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    maxPoints: Int = card.story.points,
    title: AnnotatedString = AnnotatedString(card.story.title),
    testId: String? = null,
) {
    val compact = LocalDensityMode.current == Density.COMPACT
    val verticalPadding = if (compact) 7.dp else 11.dp
    val story = card.story
    val description =
        stringResource(
            Res.string.story_row_description,
            story.title,
            card.domain,
            story.points.toString(),
            story.numComments.toString(),
        )
    val colors = MaterialTheme.colorScheme
    val rowActions = LocalRowActions.current
    Column(modifier.fillMaxWidth().background(colors.surface)) {
        Row(
            Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    if (testId != null) testTag = testId
                    if (rowActions.isNotEmpty()) customActions = rowActions
                }.clickable(onClickLabel = stringResource(Res.string.story_row_open), onClick = onOpen)
                .padding(start = 16.dp),
        ) {
            if (rank != null) {
                RankColumn(
                    rank = rank,
                    fraction = heatFraction(story.points, maxPoints),
                    isHot = card.isHot,
                    modifier = Modifier.padding(top = verticalPadding + 2.dp, bottom = verticalPadding),
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f).padding(vertical = verticalPadding)) {
                SourceLine(card)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = if (compact) 1 else RowText.COMFORTABLE_TITLE_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.opensStory(onOpen),
                )
                if (card.why.isNotEmpty()) WhyLine(card.why)
                Spacer(Modifier.height(6.dp))
                MetaLine(card, nowEpochSec, verticalPadding, onOpenComments, testId?.let { "$it-comments" })
            }
            BookmarkToggle(
                card.isSaved,
                onToggleLater,
                iconTop = verticalPadding + 2.dp,
                testId = testId?.let { "$it-save" },
            )
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun RankColumn(
    rank: Int,
    fraction: Float,
    isHot: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.widthIn(min = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = rank.toString().padStart(RowText.RANK_DIGITS, '0'),
            style = MaterialTheme.typography.rank,
            color = with(MaterialTheme.colorScheme) { if (isHot) onSurface else onSurfaceVariant },
            maxLines = 1,
            softWrap = false,
        )
        HeatBar(fraction, isHot)
    }
}

@Composable
private fun SourceLine(card: StoryCardUi) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Favicon(url = card.faviconUrl, domain = card.domain)
        Text(
            text = card.domain,
            style = MaterialTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (card.topic != null) TopicTag(card.topic)
    }
}

/** JS `.why`: what the pick has in common with stories the user read. */
@Composable
private fun WhyLine(why: List<String>) {
    val mark = stringResource(Res.string.story_row_why_mark)
    val reasons = why.joinToString(stringResource(Res.string.story_row_why_separator))
    val sentence = stringResource(Res.string.story_row_why, reasons)
    val strong = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    Text(
        text =
            buildAnnotatedString {
                // JetBrains Mono has no arrow glyph.
                withStyle(SpanStyle(fontFamily = InterFamily)) { append(mark) }
                append(" ")
                append(sentence)
                val start = length - sentence.length + sentence.indexOf(reasons)
                addStyle(strong, start, start + reasons.length)
            },
        style = MaterialTheme.typography.meta,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 5.dp),
    )
}

@Composable
private fun MetaLine(
    card: StoryCardUi,
    nowEpochSec: Long,
    bottomInset: Dp,
    onOpenComments: () -> Unit,
    commentsTestId: String?,
) {
    val colors = MaterialTheme.colorScheme
    val story = card.story
    val pointsLabel = pluralStringResource(Res.plurals.card_points, story.points, story.points)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(Res.string.story_row_points, story.points.toString()),
            style = MaterialTheme.typography.metaStrong,
            color = if (card.isHot) colors.hot else colors.onSurface,
            maxLines = 1,
            modifier = Modifier.semantics { contentDescription = pointsLabel },
        )
        CommentsButton(story.numComments, bottomInset, onOpenComments, commentsTestId)
        Text(
            text = shortAge(timeAgo(story.createdAtEpochSec, nowEpochSec)),
            style = MaterialTheme.typography.meta,
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = story.author,
            style = MaterialTheme.typography.meta,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** "14h ago" -> "14h": the row has no room for the long form. */
private fun shortAge(age: String) = age.removeSuffix(" ago")

@Composable
private fun CommentsButton(
    count: Int,
    bottomInset: Dp,
    onClick: () -> Unit,
    testId: String?,
) {
    val label = pluralStringResource(Res.plurals.card_comments, count, count)
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier =
            Modifier
                .touchTarget(bottomInset)
                .clip(RoundedCornerShape(9.dp))
                .clickable(
                    onClickLabel = stringResource(Res.string.story_row_open_comments),
                    role = Role.Button,
                    onClick = onClick,
                ).semantics {
                    contentDescription = label
                    if (testId != null) testTag = testId
                },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(Modifier.padding(bottom = bottomInset), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(Res.drawable.ic_chat),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(count.toString(), style = MaterialTheme.typography.meta, color = color, maxLines = 1)
        }
    }
}

/**
 * Makes the content at least [TouchSize] in both directions without taking that space in the row: it
 * overflows sideways, upwards, and down into the row's [bottomInset] (never into the next row).
 */
private fun Modifier.touchTarget(bottomInset: Dp) =
    layout { measurable, _ ->
        val inset = bottomInset.roundToPx()
        val width = measurable.maxIntrinsicWidth(Constraints.Infinity)
        val height = measurable.maxIntrinsicHeight(Constraints.Infinity) - inset
        val min = TouchSize.roundToPx()
        val placeable = measurable.measure(Constraints(minWidth = min, minHeight = min))
        layout(width, height) {
            placeable.place((width - placeable.width) / 2, height + inset - placeable.height)
        }
    }

@Composable
private fun BookmarkToggle(
    isSaved: Boolean,
    onToggle: () -> Unit,
    iconTop: Dp,
    testId: String?,
) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(TouchSize)
                .toggleable(
                    value = isSaved,
                    interactionSource = interactions,
                    indication = ripple(bounded = false, radius = 20.dp),
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                ).semantics { if (testId != null) testTag = testId },
        contentAlignment = Alignment.TopCenter,
    ) {
        Icon(
            painter = painterResource(if (isSaved) Res.drawable.ic_bookmark_filled else Res.drawable.ic_bookmark),
            contentDescription =
                stringResource(if (isSaved) Res.string.card_remove_later else Res.string.card_read_later),
            tint = with(MaterialTheme.colorScheme) { if (isSaved) primary else outline },
            modifier = Modifier.padding(top = iconTop).size(18.dp),
        )
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun StoryRowPreview() {
    val (hot, normal) = PreviewData.cards
    Code7Theme {
        Surface {
            Column {
                StoryRow(hot, PreviewData.NOW, {}, {}, {}, rank = 1)
                StoryRow(normal, PreviewData.NOW, {}, {}, {}, rank = 2, maxPoints = hot.story.points)
                StoryRow(normal.copy(why = listOf("rust", "compilers")), PreviewData.NOW, {}, {}, {})
                CompositionLocalProvider(LocalDensityMode provides Density.COMPACT) {
                    StoryRow(hot, PreviewData.NOW, {}, {}, {}, rank = 1)
                }
            }
        }
    }
}
