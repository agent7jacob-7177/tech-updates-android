package com.code7.techupdates.ui.sources

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.showsMySites
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.sources_add
import com.code7.techupdates.resources.sources_note
import com.code7.techupdates.resources.sources_section_hidden
import com.code7.techupdates.resources.sources_section_main
import com.code7.techupdates.resources.sources_section_more
import com.code7.techupdates.resources.sources_section_yours
import com.code7.techupdates.resources.sources_show
import com.code7.techupdates.resources.sources_show_description
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.settings.CardDivider
import com.code7.techupdates.ui.settings.SectionLabel
import com.code7.techupdates.ui.settings.SettingsCard
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** [onAddWebsite] opens "Add a website" (task 2489); without it the button is not shown. */
@Composable
fun SourcesRoute(
    onBack: () -> Unit,
    onAddWebsite: (() -> Unit)? = null,
    viewModel: SourcesViewModel = viewModel(factory = SourcesViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onBack, onAddWebsite) {
            SourcesActions(
                onBack = onBack,
                onToggle = viewModel::setEnabled,
                onAddWebsite = onAddWebsite,
                onRequestRename = viewModel::requestRename,
                onRename = viewModel::rename,
                onRequestRemove = viewModel::requestRemove,
                onConfirmRemove = viewModel::confirmRemove,
                onDismissDialog = viewModel::dismissDialog,
                onShowSite = viewModel::showSite,
            )
        }
    SourcesScreen(state, actions)
}

@Composable
fun SourcesScreen(
    state: SourcesUiState,
    actions: SourcesActions,
) {
    Scaffold(topBar = { SourcesTopBar(actions.onBack) }) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .testTag("sources-list"),
            ) {
                Column(
                    Modifier
                        .contentWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp + LocalBottomEdge.current),
                ) {
                    if (!state.isLoading) SourcesContent(state, actions)
                }
            }
        }
    }
    state.renaming?.let { RenameDialog(it, actions) }
    state.removing?.let { RemoveDialog(it, actions) }
}

@Composable
private fun SourcesContent(
    state: SourcesUiState,
    actions: SourcesActions,
) {
    val hasMySites = state.items.map { it.source }.showsMySites()
    val byKind = state.items.groupBy { it.source.kind }
    SourceGroup(Res.string.sources_section_main, 0, byKind[SourceKind.HN], state.nowEpochSec, actions, hasMySites)
    SourceGroup(Res.string.sources_section_more, 1, byKind[SourceKind.STARTER], state.nowEpochSec, actions)
    SourceGroup(Res.string.sources_section_yours, 2, byKind[SourceKind.CUSTOM], state.nowEpochSec, actions)
    actions.onAddWebsite?.let { AddWebsiteButton(it) }
    Text(
        stringResource(Res.string.sources_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
    )
    if (state.hidden.isNotEmpty()) HiddenGroup(state.hidden, actions.onShowSite)
}

/** A titled card of sources; nothing at all without [items]. */
@Composable
private fun SourceGroup(
    title: StringResource,
    index: Int,
    items: List<SourceItem>?,
    nowEpochSec: Long,
    actions: SourcesActions,
    hasMySites: Boolean = false,
) {
    if (items.isNullOrEmpty()) return
    SectionLabel(stringResource(title))
    SettingsCard(index) {
        items.forEachIndexed { position, item ->
            if (position > 0) CardDivider()
            SourceRow(item, nowEpochSec, actions, hasMySites)
        }
    }
}

@Composable
private fun HiddenGroup(
    domains: List<String>,
    onShow: (String) -> Unit,
) {
    SectionLabel(stringResource(Res.string.sources_section_hidden))
    SettingsCard(index = 3) {
        domains.forEachIndexed { position, domain ->
            if (position > 0) CardDivider()
            HiddenRow(domain, onShow)
        }
    }
}

@Composable
private fun HiddenRow(
    domain: String,
    onShow: (String) -> Unit,
) {
    val description = stringResource(Res.string.sources_show_description, domain)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 14.dp, end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteIcon(domain, domain)
        Text(domain, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        TextButton(
            onClick = { onShow(domain) },
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sources-show-$domain")
                    .semantics { contentDescription = description },
        ) {
            Text(stringResource(Res.string.sources_show))
        }
    }
}

private val PlusIcon: ImageVector =
    ImageVector
        .Builder(
            name = "Plus",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 5f)
            verticalLineToRelative(14f)
            moveTo(5f, 12f)
            horizontalLineToRelative(14f)
        }.build()

/** The dashed outline button. */
@Composable
private fun AddWebsiteButton(onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("sources-add")
            .drawBehind {
                val width = 1.5.dp.toPx()
                drawRoundRect(
                    color = color,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style =
                        Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                )
            }.heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(PlusIcon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.sources_add), style = MaterialTheme.typography.titleSmall, color = color)
    }
}

private val PreviewState =
    SourcesUiState(isLoading = false, items = (listOf(Source.HackerNews) + StarterSources.all).map { SourceItem(it) })

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun SourcesScreenPreview() {
    Code7Theme(dynamicColor = false) { SourcesScreen(PreviewState, SourcesActions(onAddWebsite = {})) }
}
