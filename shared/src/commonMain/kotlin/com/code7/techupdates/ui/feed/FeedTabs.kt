package com.code7.techupdates.ui.feed

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.components.SegmentedControl
import org.jetbrains.compose.resources.stringResource

/** The News tabs: Top, Latest and This week. */
@Composable
internal fun FeedTabs(
    state: FeedUiState,
    onSelect: (FeedTab) -> Unit,
) {
    val tabs = FeedTab.entries
    SegmentedControl(
        items = tabs.map { stringResource(it.labelRes) },
        selected = tabs.indexOf(state.tab),
        onSelect = { onSelect(tabs[it]) },
        modifier = Modifier.padding(horizontal = 16.dp),
        testIds = tabs.map { "news-tab-${it.name.lowercase()}" },
    )
}
