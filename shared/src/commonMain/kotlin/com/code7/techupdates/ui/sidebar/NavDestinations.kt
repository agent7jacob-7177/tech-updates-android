package com.code7.techupdates.ui.sidebar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.code7.techupdates.ui.components.BottomBarItem

/**
 * The four destinations of the wide layouts as one group of tabs: the sidebar shows them as rows, the icon strip as
 * icons. What they share is here: the order, the `nav-<route>` test tag, which one is selected and what a tap does
 * ([onSelect] with the route). [destination] draws one: its item, whether it is selected, what a tap calls, and the
 * modifier with the test tag that it must apply; it makes the item a [androidx.compose.ui.semantics.Role.Tab].
 */
@Composable
internal fun NavDestinations(
    items: List<BottomBarItem>,
    selectedRoute: String?,
    onSelect: (route: String) -> Unit,
    modifier: Modifier = Modifier,
    destination: @Composable (item: BottomBarItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier) -> Unit,
) {
    Column(modifier.selectableGroup()) {
        items.forEach { item ->
            destination(
                item,
                item.route == selectedRoute,
                { onSelect(item.route) },
                Modifier.testTag("nav-${item.route}"),
            )
        }
    }
}
