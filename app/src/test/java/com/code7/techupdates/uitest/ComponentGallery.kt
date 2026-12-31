package com.code7.techupdates.uitest

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_tab_for_you
import com.code7.techupdates.resources.ic_library
import com.code7.techupdates.resources.ic_news
import com.code7.techupdates.resources.ic_spark
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.ui.components.AppBottomBar
import com.code7.techupdates.ui.components.BottomBarItem
import com.code7.techupdates.ui.components.CountLine
import com.code7.techupdates.ui.components.SegmentedControl
import com.code7.techupdates.ui.components.StoryRow
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.theme.LocalDensityMode

private val BarItems =
    listOf(
        BottomBarItem("news", Res.string.nav_news, Res.drawable.ic_news),
        BottomBarItem("foryou", Res.string.feed_tab_for_you, Res.drawable.ic_spark),
        BottomBarItem("library", Res.string.nav_library, Res.drawable.ic_library),
    )

/** Every shared component on one screen, for the `components_*` goldens. */
@Composable
fun ComponentGallery() {
    val (first, second) = PreviewData.cards
    val hardware =
        second.copy(
            story = second.story.copy(title = "Nvdriver is a clean-room, open-source Rust driver for Nvidia GPUs"),
            topic = FeedTopic.builtIn(Topic.HARDWARE, visible = true),
        )
    Surface(Modifier.fillMaxSize()) {
        Column {
            Spacer(Modifier.height(8.dp))
            SegmentedControl(
                items = listOf("Top", "Latest", "This week"),
                selected = 0,
                onSelect = {},
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SegmentedControl(
                items = listOf("Read later", "Read"),
                selected = 1,
                onSelect = {},
                modifier = Modifier.padding(horizontal = 16.dp),
                badges = listOf("5", "12"),
            )
            TopicChips(selectedId = Topic.ALL.id, onSelect = {})
            CountLine(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface)) { append("2") }
                    append(" results · last 7 days · sorted by points")
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val max = first.story.points
            StoryRow(first, PreviewData.NOW, {}, {}, {}, rank = 1, maxPoints = max)
            StoryRow(hardware, PreviewData.NOW, {}, {}, {}, rank = 2, maxPoints = max)
            StoryRow(second.copy(why = listOf("rust", "compilers")), PreviewData.NOW, {}, {}, {})
            CompositionLocalProvider(LocalDensityMode provides Density.COMPACT) {
                StoryRow(first, PreviewData.NOW, {}, {}, {}, rank = 3, maxPoints = max)
                StoryRow(hardware, PreviewData.NOW, {}, {}, {}, rank = 4, maxPoints = max)
            }
            Spacer(Modifier.weight(1f))
            AppBottomBar(BarItems, selectedRoute = "news", onSelect = {})
        }
    }
}
