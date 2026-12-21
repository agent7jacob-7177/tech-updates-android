package com.code7.techupdates.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.meta

private val SidebarWidth = 280.dp
private val InspectorWidth = 420.dp

/**
 * Three-zone scaffold for expanded widths: a fixed 280 dp left sidebar slot,
 * a flexible middle [content] slot, and a fixed 420 dp right inspector slot.
 */
@Composable
fun ThreeZoneScaffold(
    sidebar: @Composable () -> Unit,
    content: @Composable () -> Unit,
    inspector: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxSize()) {
        Box(
            Modifier
                .width(SidebarWidth)
                .fillMaxHeight()
                .testTag("three-zone-sidebar"),
        ) {
            sidebar()
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .testTag("three-zone-content"),
        ) {
            content()
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(
            Modifier
                .width(InspectorWidth)
                .fillMaxHeight()
                .testTag("three-zone-inspector"),
        ) {
            inspector()
        }
    }
}

/** Temporary placeholder surface for a side slot until its content is wired up. */
@Composable
fun ThreeZonePlaceholder(
    label: String,
    insetsSides: WindowInsetsSides,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + insetsSides))
                .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
