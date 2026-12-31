package com.code7.techupdates.ui.sidebar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_bookmark
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.ic_library
import com.code7.techupdates.resources.ic_news
import com.code7.techupdates.resources.library_tab_later
import com.code7.techupdates.resources.library_tab_read
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.resources.sidebar_feeds
import com.code7.techupdates.resources.sidebar_topics
import com.code7.techupdates.resources.topics_edit
import com.code7.techupdates.resources.topics_edit_label
import com.code7.techupdates.ui.components.BottomBarItem
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.feed.Wordmark
import com.code7.techupdates.ui.feed.labelRes
import com.code7.techupdates.ui.feed.rowLabel
import com.code7.techupdates.ui.feed.testName
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.library.LibraryTab
import com.code7.techupdates.ui.settings.SectionLabel
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import com.code7.techupdates.ui.theme.meta
import com.code7.techupdates.ui.theme.topicColor
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Width of the sidebar, including the divider at its right edge. */
val SidebarWidth = 280.dp

private val RowHeight = 48.dp
private val WordmarkHeight = 56.dp
private val EditWidth = 56.dp
private val RowShape = RoundedCornerShape(10.dp)

/** What the sidebar offers besides the destinations: the counts of the library's two lists. */
data class SidebarCounts(
    val later: Int? = null,
    val read: Int? = null,
)

/** What the sidebar does; each selection is handled by the app shell, which owns the state. */
data class SidebarActions(
    val onSelectDestination: (route: String) -> Unit = {},
    val onSelectFeed: (FeedTab) -> Unit = {},
    val onSelectLibraryTab: (LibraryTab) -> Unit = {},
    val onSelectTopic: (topicId: String) -> Unit = {},
    val onEditTopics: () -> Unit = {},
)

/**
 * The navigation of the Expanded layout, in place of the bottom bar: wordmark, the four destinations, the feeds,
 * the library's lists with their counts and the topics. [selection] says what is highlighted. Scrolls when the
 * window is low. The test tags are the ones the bottom bar, the feed tabs, the topic chips and the library tabs had.
 */
@Composable
fun AppSidebar(
    items: List<BottomBarItem>,
    selection: SidebarSelection,
    counts: SidebarCounts,
    actions: SidebarActions,
    modifier: Modifier = Modifier,
    /** The user's topics; null while they are being read. */
    topics: List<FeedTopic>? = FeedTopic.Defaults,
) {
    Row(modifier.width(SidebarWidth).fillMaxHeight().testTag("sidebar")) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Start + WindowInsetsSides.Top + WindowInsetsSides.Bottom,
                    ),
                ).verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = WordmarkHeight), contentAlignment = Alignment.CenterStart) {
                Wordmark(Modifier.padding(horizontal = 8.dp))
            }
            Destinations(items, selection, actions)
            FeedsSection(selection, actions)
            LibrarySection(selection, counts, actions)
            TopicsSection(topics, selection, actions)
            Spacer(Modifier.size(8.dp))
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun FeedsSection(
    selection: SidebarSelection,
    actions: SidebarActions,
) {
    Section(stringResource(Res.string.sidebar_feeds)) {
        FeedTab.entries.forEach { tab ->
            SidebarRow(
                label = stringResource(tab.labelRes),
                selected = selection.feed == tab,
                onClick = { actions.onSelectFeed(tab) },
                modifier = Modifier.testTag("news-tab-${tab.name.lowercase()}"),
                role = Role.Tab,
            )
        }
    }
}

@Composable
private fun LibrarySection(
    selection: SidebarSelection,
    counts: SidebarCounts,
    actions: SidebarActions,
) {
    Section(stringResource(Res.string.nav_library)) {
        LibraryTab.entries.forEach { tab ->
            val later = tab == LibraryTab.LATER
            SidebarRow(
                label =
                    stringResource(
                        if (later) Res.string.library_tab_later else Res.string.library_tab_read,
                    ),
                selected = selection.libraryTab == tab,
                onClick = { actions.onSelectLibraryTab(tab) },
                modifier = Modifier.testTag("library-tab-${tab.name.lowercase()}"),
                role = Role.Tab,
                icon = if (later) Res.drawable.ic_bookmark else Res.drawable.ic_check,
                count = if (later) counts.later else counts.read,
            )
        }
    }
}

@Composable
private fun TopicsSection(
    topics: List<FeedTopic>?,
    selection: SidebarSelection,
    actions: SidebarActions,
) {
    val edit: (@Composable () -> Unit)? =
        if (topics != null) {
            { EditTopicsLink(actions.onEditTopics) }
        } else {
            null
        }
    val chosenRow = rememberChosenRow(selection.topicId.takeIf { topics != null })
    Section(stringResource(Res.string.sidebar_topics), trailing = edit) {
        SidebarRow(
            label = stringResource(Topic.ALL.labelRes),
            selected = selection.topicId == Topic.ALL.id,
            onClick = { actions.onSelectTopic(Topic.ALL.id) },
            modifier = Modifier.testTag("${selection.topicTagPrefix}-topic-all"),
        )
        topics.orEmpty().filter { it.visible }.forEach { topic ->
            SidebarRow(
                label = topic.rowLabel(),
                selected = selection.topicId == topic.id,
                onClick = { actions.onSelectTopic(topic.id) },
                modifier =
                    Modifier
                        .testTag("${selection.topicTagPrefix}-topic-${topic.testName}")
                        .then(
                            if (selection.topicId ==
                                topic.id
                            ) {
                                Modifier.bringIntoViewRequester(chosenRow)
                            } else {
                                Modifier
                            },
                        ),
                dot = MaterialTheme.colorScheme.topicColor(topic),
            )
        }
    }
}

/**
 * For the row of the chosen topic: brings it into sight when [topicId] becomes another one, as after "Add a topic",
 * whose row can be below the window. Not for the first one: at the start the destinations at the top stay in sight.
 */
@Composable
private fun rememberChosenRow(topicId: String?): BringIntoViewRequester {
    val row = remember { BringIntoViewRequester() }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(topicId) {
        if (topicId == null) return@LaunchedEffect
        if (shown != null && shown != topicId && topicId.isNotEmpty()) row.bringIntoView()
        shown = topicId
    }
    return row
}

/** "Edit" beside the "Topics" heading. Its touch target is taller than the heading and takes no room there. */
@Composable
private fun EditTopicsLink(onClick: () -> Unit) {
    Box(
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
            }.size(width = EditWidth, height = RowHeight)
            .clip(RowShape)
            .clickable(
                onClickLabel = stringResource(Res.string.topics_edit_label),
                role = Role.Button,
                onClick = onClick,
            ).testTag("sidebar-topics-edit"),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            text = stringResource(Res.string.topics_edit),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            // Level with the heading's text, which has more padding above than below.
            // Its end is level with the counts of the rows.
            modifier = Modifier.offset(y = 3.dp).padding(end = 4.dp),
        )
    }
}

@Composable
private fun Destinations(
    items: List<BottomBarItem>,
    selection: SidebarSelection,
    actions: SidebarActions,
) {
    NavDestinations(items, selection.route, actions.onSelectDestination) { item, selected, onClick, tag ->
        SidebarRow(
            label = stringResource(item.label),
            selected = selected,
            onClick = onClick,
            modifier = tag,
            icon = item.icon,
            role = Role.Tab,
            emphasised = true,
        )
    }
}

@Composable
private fun Section(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.padding(top = 12.dp).selectableGroup()) {
        // Above the first row, which the trailing link's touch target overlaps.
        Box(Modifier.fillMaxWidth().zIndex(1f).padding(horizontal = 8.dp)) {
            SectionLabel(title)
            if (trailing != null) Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
        }
        content()
    }
}

@Composable
private fun SidebarRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: DrawableResource? = null,
    dot: Color? = null,
    count: Int? = null,
    role: Role = Role.RadioButton,
    emphasised: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val feedback = LocalTouchFeedback.current
    val select = {
        if (!selected) feedback.play(FeedbackEvent.SELECT)
        onClick()
    }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = RowHeight)
                .clip(RowShape)
                .background(if (selected) colors.primaryContainer else colors.surfaceContainerLow, RowShape)
                .selectable(selected = selected, role = role, onClick = select)
                .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            icon != null -> {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = if (selected) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            dot != null -> {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    Spacer(Modifier.size(8.dp).background(dot, CircleShape))
                }
            }

            // Keeps every label on the same line down the sidebar.
            else -> {
                Spacer(Modifier.size(20.dp))
            }
        }
        Text(
            text = label,
            style = if (emphasised) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else null,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(text = count.toString(), style = MaterialTheme.typography.meta, color = colors.onSurfaceVariant)
        }
    }
}

@Preview(name = "Light", widthDp = 280, heightDp = 800)
@Preview(name = "Dark", widthDp = 280, heightDp = 800, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun AppSidebarPreview() {
    Code7Theme(dynamicColor = false) {
        AppSidebar(
            items =
                listOf(
                    BottomBarItem("news", Res.string.nav_news, Res.drawable.ic_news),
                    BottomBarItem("library", Res.string.nav_library, Res.drawable.ic_library),
                ),
            selection = SidebarSelection(route = "news", feed = FeedTab.TOP, topicId = "AI", topicTagPrefix = "news"),
            counts = SidebarCounts(later = 12, read = 87),
            actions = SidebarActions(),
        )
    }
}
