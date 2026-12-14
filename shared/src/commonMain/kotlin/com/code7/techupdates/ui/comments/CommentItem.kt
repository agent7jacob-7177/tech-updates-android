package com.code7.techupdates.ui.comments

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.techupdates.domain.CommentMask
import com.code7.techupdates.domain.ThreadNode
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_blocked
import com.code7.techupdates.resources.comments_collapse
import com.code7.techupdates.resources.comments_deleted
import com.code7.techupdates.resources.comments_expand
import com.code7.techupdates.resources.comments_hidden
import com.code7.techupdates.resources.comments_menu_long_click
import com.code7.techupdates.resources.comments_op
import com.code7.techupdates.resources.comments_replies_hidden
import com.code7.techupdates.resources.comments_show
import com.code7.techupdates.resources.ic_arrow_up
import com.code7.techupdates.ui.components.rememberEntrance
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import com.code7.techupdates.ui.theme.commentRail
import com.code7.techupdates.ui.theme.meta
import com.code7.techupdates.ui.theme.metaStrong
import com.code7.techupdates.ui.theme.tag
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private object Thread {
    /** Deeper replies keep this indentation so text stays readable on phones. */
    const val MAX_VISUAL_LEVEL = 6
    const val RAIL_ALPHA = 0.55f
    const val CHEVRON_DEGREES = 90f
}

private object Pop {
    const val MILLIS = 500
    const val START_SCALE = 0.7f

    /** Overshoots its target. */
    val Easing = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)
    val Origin = TransformOrigin(0f, 0.5f)
}

private val ThreadStart = 12.dp
private val Indent = 14.dp
private val RailInset = 5.dp
private val RailWidth = 2.dp
private val MinTouchHeight = 48.dp
private val ChipShape = RoundedCornerShape(7.dp)
private val BadgeShape = RoundedCornerShape(4.dp)

/** Nesting level drawn for a comment at [depth] (0-based): 1-based and capped. */
internal fun visualLevel(depth: Int): Int = minOf(depth + 1, Thread.MAX_VISUAL_LEVEL)

/** Where the text of a comment at [depth] starts. */
internal fun commentIndent(depth: Int): Dp = ThreadStart + Indent * visualLevel(depth) + 4.dp

/** Whether a comment is by the story's author; deleted comments and unknown authors never are. */
internal fun isOriginalPoster(
    author: String?,
    storyAuthor: String?,
): Boolean = !author.isNullOrEmpty() && author == storyAuthor

/**
 * One comment row (port of JS `commentNode`): author · time, the comment text, and "N replies hidden"
 * when its replies are folded. Nesting is shown with one coloured rail per level, capped at
 * [Thread.MAX_VISUAL_LEVEL]. Tapping a comment with replies folds / unfolds them. Every comment has a
 * "⋮" menu (also opened by a long press) to report, hide or block; hidden and blocked comments become
 * a placeholder row ([CommentMask]) whose replies stay in the list.
 */
@Composable
fun CommentItem(
    node: ThreadNode,
    collapsed: Boolean,
    nowEpochSec: Long,
    onToggle: (Long) -> Unit,
    modifier: Modifier = Modifier,
    storyAuthor: String? = null,
    onReport: (Long) -> Unit = {},
    onHide: (Long) -> Unit = {},
    onBlock: (String) -> Unit = {},
    onShow: (Long) -> Unit = {},
    initialMenuOpen: Boolean = false,
) {
    val level = visualLevel(node.depth)
    val toggleLabel = stringResource(if (collapsed) Res.string.comments_expand else Res.string.comments_collapse)
    val menuLabel = stringResource(Res.string.comments_menu_long_click)
    var menuOpen by remember { mutableStateOf(initialMenuOpen) }
    val hasMenu = node.mask == CommentMask.NONE && node.html != null
    val folds = node.hasReplies
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .commentClicks(
                    foldLabel = toggleLabel.takeIf { folds },
                    menuLabel = menuLabel.takeIf { hasMenu },
                    onFold = { onToggle(node.id) },
                    onMenu = { menuOpen = true },
                ).rails(level, MaterialTheme.colorScheme)
                .heightIn(min = MinTouchHeight)
                .padding(start = commentIndent(node.depth), end = 4.dp, bottom = 9.dp),
    ) {
        when (node.mask) {
            CommentMask.NONE -> {
                CommentHeader(
                    node = node,
                    level = level,
                    isOp = isOriginalPoster(node.author, storyAuthor),
                    nowEpochSec = nowEpochSec,
                ) {
                    if (hasMenu) {
                        CommentMenuButton(
                            expanded = menuOpen,
                            onExpandedChange = { menuOpen = it },
                            author = node.author,
                            onReport = { onReport(node.id) },
                            onHide = { onHide(node.id) },
                            onBlock = onBlock,
                        )
                    }
                }
                Column(Modifier.padding(end = 12.dp)) { CommentBody(node.html) }
            }

            CommentMask.HIDDEN -> {
                HiddenRow { onShow(node.id) }
            }

            CommentMask.BLOCKED -> {
                PlaceholderRow(stringResource(Res.string.comments_blocked))
            }
        }
        if (collapsed && node.hasReplies) {
            FoldChip(node.replyCount, level, Modifier.padding(top = 7.dp, end = 12.dp))
        }
    }
}

/** Draws the first [levels] rails, from the start edge. */
internal fun Modifier.rails(
    levels: Int,
    colors: ColorScheme,
): Modifier =
    drawBehind {
        for (level in 1..levels) {
            val start = (ThreadStart + Indent * (level - 1) + RailInset).toPx()
            val width = RailWidth.toPx()
            drawRoundRect(
                color = colors.commentRail(level),
                topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - start - width else start, 0f),
                size = Size(width, size.height),
                cornerRadius = CornerRadius(width / 2),
                alpha = Thread.RAIL_ALPHA,
            )
        }
    }

// No content descriptions in here: on the merged (clickable) row they would replace the comment's text in TalkBack.
@Composable
private fun CommentHeader(
    node: ThreadNode,
    level: Int,
    isOp: Boolean,
    nowEpochSec: Long,
    menu: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = MenuButtonSize),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = node.author ?: stringResource(Res.string.comments_deleted),
                style = MaterialTheme.typography.metaStrong,
                color = if (node.author == null) colors.onSurfaceVariant else colors.commentRailText(level),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isOp) OpBadge()
            if (node.createdAtEpochSec > 0) {
                Text(
                    text = timeAgo(node.createdAtEpochSec, nowEpochSec).removeSuffix(" ago"),
                    style = MaterialTheme.typography.meta,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        menu()
    }
}

@Composable
private fun OpBadge() {
    Text(
        text = stringResource(Res.string.comments_op),
        style = MaterialTheme.typography.tag.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onPrimary,
        maxLines = 1,
        modifier =
            Modifier
                .background(MaterialTheme.colorScheme.primary, BadgeShape)
                .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun FoldChip(
    hidden: Int,
    level: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background = colors.foldChip(level)
    val color = colors.commentRailText(level, on = background)
    val pop = rememberEntrance(tween(Pop.MILLIS, easing = Pop.Easing))
    Row(
        modifier =
            modifier
                .graphicsLayer {
                    val scale = Pop.START_SCALE + (1f - Pop.START_SCALE) * pop.value
                    scaleX = scale
                    scaleY = scale
                    alpha = pop.value.coerceIn(0f, 1f)
                    transformOrigin = Pop.Origin
                }.background(background, ChipShape)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            painterResource(Res.drawable.ic_arrow_up),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp).rotate(chevronAngle()),
        )
        Text(
            text = pluralStringResource(Res.plurals.comments_replies_hidden, hidden, hidden),
            style = MaterialTheme.typography.metaStrong,
            color = color,
        )
    }
}

/** Turns the "up" chevron toward the hidden replies. */
@Composable
private fun chevronAngle(): Float =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) -Thread.CHEVRON_DEGREES else Thread.CHEVRON_DEGREES

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun CommentItemPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Column {
                CommentsPreviewData.rows.forEach { node ->
                    CommentItem(
                        node = node,
                        collapsed = node.id in CommentsPreviewData.folded,
                        nowEpochSec = CommentsPreviewData.NOW,
                        onToggle = {},
                        storyAuthor = CommentsPreviewData.story.author,
                    )
                }
            }
        }
    }
}
