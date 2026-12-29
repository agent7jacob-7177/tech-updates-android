package com.code7.techupdates.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_library
import com.code7.techupdates.resources.ic_news
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val BarHeight = 66.dp
private val IndicatorShape = RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)

/** Bottom navigation: the selected item has a bar on the top edge and a primary icon. */
@Composable
fun AppBottomBar(
    items: List<BottomBarItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Box {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier
                    .contentWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    ).padding(horizontal = 6.dp)
                    .selectableGroup(),
            ) {
                items.forEach { item ->
                    BottomBarTab(
                        item = item,
                        isSelected = item.route == selectedRoute,
                        onClick = { onSelect(item.route) },
                        modifier = Modifier.weight(1f).testTag("nav-${item.route}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBarTab(
    item: BottomBarItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val feedback = LocalTouchFeedback.current
    val select = {
        if (!isSelected) feedback.play(FeedbackEvent.SELECT)
        onClick()
    }
    Box(
        modifier =
            modifier
                .heightIn(min = BarHeight)
                .selectable(selected = isSelected, role = Role.Tab, onClick = select),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (isSelected) Spacer(Modifier.size(28.dp, 3.dp).background(colors.primary, IndicatorShape))
        Column(
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(Modifier.size(52.dp, 28.dp), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(item.icon),
                    contentDescription = null,
                    tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                stringResource(item.label),
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview
@Composable
private fun AppBottomBarPreview() {
    Code7Theme {
        AppBottomBar(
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
