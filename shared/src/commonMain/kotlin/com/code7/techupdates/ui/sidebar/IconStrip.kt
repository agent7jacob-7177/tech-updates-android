package com.code7.techupdates.ui.sidebar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_library
import com.code7.techupdates.resources.ic_news
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.ui.components.BottomBarItem
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Width of the icon strip without the safe-area inset, including the divider at its right edge. */
val IconStripWidth = 56.dp

private val ButtonSize = 48.dp
private val ButtonShape = RoundedCornerShape(10.dp)

/**
 * The navigation of the Tall layout (a tablet held upright), in place of the bottom bar: the four destinations as
 * icons, 48 dp targets, the label as their description. It has no feeds, lists or topics; the screens keep those.
 * Same tags, tab role and selected style as the sidebar's destinations. The window's start and top insets are added
 * to its width and padding, so the strip is [IconStripWidth] plus the inset wide.
 */
@Composable
fun IconStrip(
    items: List<BottomBarItem>,
    selectedRoute: String?,
    onSelect: (route: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val feedback = LocalTouchFeedback.current
    Row(modifier.fillMaxHeight().testTag("icon-strip")) {
        Box(
            Modifier
                .fillMaxHeight()
                .background(colors.surfaceContainerLow)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Top))
                .width(IconStripWidth - DividerWidth),
        ) {
            NavDestinations(
                items = items,
                selectedRoute = selectedRoute,
                onSelect = onSelect,
                modifier = Modifier.padding(vertical = 8.dp).width(IconStripWidth - DividerWidth),
            ) { item, selected, onClick, tag ->
                val label = stringResource(item.label)
                Box(
                    Modifier.width(IconStripWidth - DividerWidth).heightIn(min = ButtonSize + 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            tag
                                .size(ButtonSize)
                                .clip(ButtonShape)
                                .background(
                                    if (selected) colors.primaryContainer else colors.surfaceContainerLow,
                                    ButtonShape,
                                ).selectable(selected = selected, role = Role.Tab) {
                                    if (!selected) feedback.play(FeedbackEvent.SELECT)
                                    onClick()
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(item.icon),
                            contentDescription = label,
                            tint = if (selected) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        VerticalDivider(color = colors.outlineVariant)
    }
}

private val DividerWidth = 1.dp

@Preview(name = "Light", widthDp = 56, heightDp = 400)
@Preview(name = "Dark", widthDp = 56, heightDp = 400, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun IconStripPreview() {
    Code7Theme(dynamicColor = false) {
        IconStrip(
            items =
                listOf(
                    BottomBarItem("news", Res.string.nav_news, Res.drawable.ic_news),
                    BottomBarItem("library", Res.string.nav_library, Res.drawable.ic_library),
                ),
            selectedRoute = "news",
            onSelect = {},
        )
    }
}
