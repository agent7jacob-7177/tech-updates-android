package com.code7.techupdates.ui.reader

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.R
import com.code7.techupdates.ui.components.Motion
import com.code7.techupdates.ui.components.rememberEntrance
import com.code7.techupdates.ui.theme.Code7Theme

private val DockHeight = 52.dp
private val DockShape = RoundedCornerShape(18.dp)
private val ItemShape = RoundedCornerShape(13.dp)

private object DockMotion {
    const val RISE_MILLIS = 600
    const val DELAY_MILLIS = 700
}

private object DockLayout {
    /** From this font scale on, "Save" shows only its icon, so the other labels keep their room. */
    const val LARGE_FONT_SCALE = 1.3f

    /** Where the fade above the dock reaches the full background colour. */
    const val FADE_END = 0.35f
}

/**
 * The floating action bar at the bottom of the reader: Save, comments and the primary action. The text
 * behind it fades into the background. [modifier] goes on the whole area, fade included.
 */
@Composable
internal fun ReaderDock(
    state: ReaderUiState,
    actions: ReaderActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val entrance =
        rememberEntrance(tween(DockMotion.RISE_MILLIS, DockMotion.DELAY_MILLIS, Motion.RiseEasing))
    Box(
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(0f to Color.Transparent, DockLayout.FADE_END to colors.background),
            ).windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, top = 28.dp, end = 16.dp, bottom = 18.dp)
            .graphicsLayer {
                alpha = entrance.value
                translationY = (1f - entrance.value) * Motion.RiseDistance.toPx()
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = DockShape,
            color = colors.surfaceContainer,
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, colors.outlineVariant),
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.heightIn(min = DockHeight).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val story = state.story
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (story != null) {
                        SaveItem(state.isSaved, actions.onToggleLater)
                        if (story.originalUrl != null) CommentsItem(story.story.numComments, actions.onOpenComments)
                    }
                }
                PrimaryItem(story, actions, Modifier.weight(1f, fill = false))
            }
        }
    }
}

@Composable
private fun SaveItem(
    isSaved: Boolean,
    onToggle: () -> Unit,
) {
    val label = stringResource(if (isSaved) R.string.reader_unsave else R.string.reader_save)
    Box(
        Modifier
            .clip(ItemShape)
            .toggleable(value = isSaved, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = label }
            .touchArea(),
        contentAlignment = Alignment.Center,
    ) {
        DockContent(
            icon = if (isSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            label =
                stringResource(if (isSaved) R.string.reader_dock_saved else R.string.reader_dock_save)
                    .takeIf { LocalDensity.current.fontScale < DockLayout.LARGE_FONT_SCALE },
            iconTint = with(MaterialTheme.colorScheme) { if (isSaved) primary else onSurface },
        )
    }
}

@Composable
private fun CommentsItem(
    count: Int,
    onClick: () -> Unit,
) {
    val label = pluralStringResource(R.plurals.reader_discuss, count, count)
    Box(
        Modifier
            .clip(ItemShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .touchArea(),
        contentAlignment = Alignment.Center,
    ) {
        DockContent(R.drawable.ic_chat, count.toString())
    }
}

/**
 * The filled button: the article's site, or the discussion for a self post. While the story is still
 * loading it opens the Hacker News thread, so the reader is never a dead end.
 */
@Composable
private fun PrimaryItem(
    story: ReaderStory?,
    actions: ReaderActions,
    modifier: Modifier = Modifier,
) {
    val openOriginal = stringResource(R.string.reader_open_original)
    when {
        story == null -> {
            val label = stringResource(R.string.reader_open_on_hn)
            PrimaryButton(R.drawable.ic_open_external, label, openOriginal, label, actions.onOpenInBrowser, modifier)
        }

        story.originalUrl != null -> {
            PrimaryButton(
                icon = R.drawable.ic_open_external,
                label = story.domain,
                description = openOriginal,
                clickLabel = stringResource(R.string.reader_continue_on, story.domain),
                onClick = actions.onContinueOnSite,
                modifier = modifier,
            )
        }

        else -> {
            val count = story.story.numComments
            PrimaryButton(
                icon = R.drawable.ic_chat,
                label = stringResource(R.string.reader_dock_discussion, count.toString()),
                description = pluralStringResource(R.plurals.reader_discuss, count, count),
                clickLabel = null,
                onClick = actions.onOpenComments,
                modifier = modifier,
            )
        }
    }
}

/** A 40dp pill in a touch target as tall as the dock. */
@Composable
private fun PrimaryButton(
    @DrawableRes icon: Int,
    label: String,
    description: String,
    clickLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier
            .clickable(
                interactionSource = interactions,
                indication = null,
                onClickLabel = clickLabel,
                role = Role.Button,
                onClick = onClick,
            ).semantics { contentDescription = description }
            .touchArea(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .clip(ItemShape)
                .background(colors.primary)
                .indication(interactions, ripple(color = colors.onPrimary))
                .heightIn(min = 40.dp),
            contentAlignment = Alignment.Center,
        ) {
            DockContent(icon, label, iconTint = colors.onPrimary, textColor = colors.onPrimary)
        }
    }
}

private fun Modifier.touchArea() = widthIn(min = 48.dp).heightIn(min = DockHeight)

@Composable
private fun DockContent(
    @DrawableRes icon: Int,
    label: String?,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        Modifier.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReaderDockPreview() {
    Code7Theme(dynamicColor = false) {
        Surface { ReaderDock(ReaderPreviewData.article, ReaderActions()) }
    }
}
