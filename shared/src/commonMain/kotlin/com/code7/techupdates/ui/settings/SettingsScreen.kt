package com.code7.techupdates.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.settings_background_download
import com.code7.techupdates.resources.settings_background_download_summary
import com.code7.techupdates.resources.settings_blocked_close
import com.code7.techupdates.resources.settings_blocked_empty
import com.code7.techupdates.resources.settings_blocked_row
import com.code7.techupdates.resources.settings_blocked_row_summary
import com.code7.techupdates.resources.settings_blocked_row_summary_none
import com.code7.techupdates.resources.settings_blocked_title
import com.code7.techupdates.resources.settings_cancel
import com.code7.techupdates.resources.settings_density
import com.code7.techupdates.resources.settings_density_comfortable
import com.code7.techupdates.resources.settings_density_compact
import com.code7.techupdates.resources.settings_dynamic_color
import com.code7.techupdates.resources.settings_dynamic_color_summary
import com.code7.techupdates.resources.settings_dynamic_color_unsupported
import com.code7.techupdates.resources.settings_mobile_data
import com.code7.techupdates.resources.settings_mobile_data_summary
import com.code7.techupdates.resources.settings_reset_confirm
import com.code7.techupdates.resources.settings_reset_done
import com.code7.techupdates.resources.settings_reset_message
import com.code7.techupdates.resources.settings_reset_row
import com.code7.techupdates.resources.settings_reset_row_summary
import com.code7.techupdates.resources.settings_reset_title
import com.code7.techupdates.resources.settings_section_appearance
import com.code7.techupdates.resources.settings_section_comments
import com.code7.techupdates.resources.settings_section_downloads
import com.code7.techupdates.resources.settings_section_for_you
import com.code7.techupdates.resources.settings_theme
import com.code7.techupdates.resources.settings_theme_dark
import com.code7.techupdates.resources.settings_theme_light
import com.code7.techupdates.resources.settings_theme_system_short
import com.code7.techupdates.resources.settings_unblock
import com.code7.techupdates.resources.settings_unblock_description
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.DynamicColor
import com.code7.techupdates.ui.theme.PreviewUiMode
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ThemeMode.labelRes: StringResource
    get() =
        when (this) {
            ThemeMode.SYSTEM -> Res.string.settings_theme_system_short
            ThemeMode.LIGHT -> Res.string.settings_theme_light
            ThemeMode.DARK -> Res.string.settings_theme_dark
        }

private val Density.labelRes: StringResource
    get() =
        when (this) {
            Density.COMFORTABLE -> Res.string.settings_density_comfortable
            Density.COMPACT -> Res.string.settings_density_compact
        }

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    onOpenSources: () -> Unit = {},
    onOpenTopics: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val platform = rememberPlatformActions()
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                SettingsEvent.LearningReset -> {
                    snackbarHostState.showSnackbar(getString(Res.string.settings_reset_done))
                }
            }
        }
    }
    val actions =
        remember(viewModel, platform, onOpenSources, onOpenTopics) {
            SettingsActions(
                onOpenSources = onOpenSources,
                onOpenTopics = onOpenTopics,
                onSelectTheme = viewModel::selectTheme,
                onDynamicColorChange = viewModel::setDynamicColor,
                onSelectDensity = viewModel::selectDensity,
                onShowImagesChange = viewModel::setShowImages,
                onImagesWifiOnlyChange = viewModel::setImagesWifiOnly,
                onSoundsChange = viewModel::setSounds,
                onVibrationChange = viewModel::setVibration,
                onBackgroundDownloadChange = viewModel::setBackgroundDownload,
                onMobileDataChange = viewModel::setDownloadOnMobileData,
                onRequestReset = viewModel::requestReset,
                onDismissReset = viewModel::dismissReset,
                onConfirmReset = viewModel::confirmReset,
                onOpenLink = platform::openInBrowser,
                onSendMail = platform::openMail,
                onOpenBlocked = viewModel::openBlocked,
                onCloseBlocked = viewModel::closeBlocked,
                onUnblock = viewModel::unblock,
            )
        }
    SettingsScreen(state, actions, snackbarHostState)
}

/** Order the cards rise in. */
internal object CardIndex {
    const val SOURCES = 0
    const val APPEARANCE = 1
    const val IMAGES = 2
    const val SOUND_AND_TOUCH = 3
    const val DOWNLOADS = 4
    const val FOR_YOU = 5
    const val COMMENTS = 6
    const val CONTACT = 7
    const val ABOUT = 8
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    // Where the Contact us section starts in the scrolling content, for the top bar's button.
    var contactTop by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = { SettingsTopBar(onContact = { scope.launch { scrollState.animateScrollTo(contactTop) } }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scrollState),
            ) {
                // Its own column, so positions in it do not move with the scrolling.
                Column(
                    Modifier
                        .contentWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp + LocalBottomEdge.current),
                ) {
                    if (!state.isLoading) {
                        NewsSection(state, actions)
                        AppearanceSection(state, actions)
                        ImagesSection(state, actions)
                        SoundAndTouchSection(state, actions)
                        DownloadsSection(state, actions)
                    }
                    ForYouSection(actions.onRequestReset)
                    CommentsSection(state.blockedAuthors.size, actions.onOpenBlocked)
                    ContactSection(
                        onSendMail = actions.onSendMail,
                        onOpenLink = actions.onOpenLink,
                        modifier = Modifier.onPlaced { contactTop = it.positionInParent().y.toInt() },
                    )
                    AboutSection(state.versionLabel, actions.onOpenLink)
                }
            }
        }
    }
    if (state.confirmingReset) ResetDialog(actions)
    if (state.showingBlocked) BlockedUsersDialog(state.blockedAuthors, actions)
}

@Composable
private fun AppearanceSection(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val feedback = LocalTouchFeedback.current
    // Choosing what is already chosen is silent.
    val select = { index: Int, selected: Int -> if (index != selected) feedback.play(FeedbackEvent.SELECT) }
    SectionLabel(stringResource(Res.string.settings_section_appearance))
    SettingsCard(CardIndex.APPEARANCE) {
        ChoiceBlock(
            title = stringResource(Res.string.settings_theme),
            items = ThemeMode.entries.map { stringResource(it.labelRes) },
            selected = state.themeMode.ordinal,
            onSelect = {
                select(it, state.themeMode.ordinal)
                actions.onSelectTheme(ThemeMode.entries[it])
            },
            testIds = ThemeMode.entries.map { "settings-theme-${it.name.lowercase()}" },
        )
        // Only Android has wallpaper colours; elsewhere the row would only say what is missing.
        if (DynamicColor.offered) {
            CardDivider()
            DynamicColorRow(state, selecting(actions.onDynamicColorChange))
        }
        CardDivider()
        ChoiceBlock(
            title = stringResource(Res.string.settings_density),
            items = Density.entries.map { stringResource(it.labelRes) },
            selected = state.density.ordinal,
            onSelect = {
                select(it, state.density.ordinal)
                actions.onSelectDensity(Density.entries[it])
            },
            testIds = Density.entries.map { "settings-density-${it.name.lowercase()}" },
        ) {
            DensityPreview(state.density, Modifier.padding(top = 4.dp, bottom = 5.dp))
        }
    }
}

@Composable
private fun DynamicColorRow(
    state: SettingsUiState,
    onChange: (Boolean) -> Unit,
) {
    val supported = state.dynamicColorSupported
    val dynamicOn = supported && state.dynamicColor
    SettingsRow(
        title = stringResource(Res.string.settings_dynamic_color),
        summary =
            stringResource(
                if (supported) {
                    Res.string.settings_dynamic_color_summary
                } else {
                    Res.string.settings_dynamic_color_unsupported
                },
            ),
        modifier =
            Modifier.testTag("settings-dynamic-color").toggleable(
                value = dynamicOn,
                enabled = supported,
                role = Role.Switch,
                onValueChange = onChange,
            ),
    ) {
        Switch(checked = dynamicOn, onCheckedChange = null, enabled = supported)
    }
}

@Composable
private fun DownloadsSection(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    SectionLabel(stringResource(Res.string.settings_section_downloads))
    SettingsCard(CardIndex.DOWNLOADS) {
        SwitchRow(
            title = stringResource(Res.string.settings_background_download),
            summary = stringResource(Res.string.settings_background_download_summary),
            checked = state.backgroundDownload,
            onChange = selecting(actions.onBackgroundDownloadChange),
            modifier = Modifier.testTag("settings-background-download"),
        )
        CardDivider()
        SwitchRow(
            title = stringResource(Res.string.settings_mobile_data),
            summary = stringResource(Res.string.settings_mobile_data_summary),
            checked = state.backgroundDownload && state.downloadOnMobileData,
            enabled = state.backgroundDownload,
            onChange = selecting(actions.onMobileDataChange),
            modifier = Modifier.testTag("settings-mobile-data"),
        )
    }
}

@Composable
private fun ForYouSection(onRequestReset: () -> Unit) {
    SectionLabel(stringResource(Res.string.settings_section_for_you))
    SettingsCard(CardIndex.FOR_YOU) {
        SettingsRow(
            title = stringResource(Res.string.settings_reset_row),
            summary = stringResource(Res.string.settings_reset_row_summary),
            modifier = Modifier.testTag("settings-reset").clickable(role = Role.Button, onClick = onRequestReset),
        ) {
            RowIcon(rememberVectorPainter(ChevronIcon))
        }
    }
}

@Composable
private fun ResetDialog(actions: SettingsActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissReset,
        title = { Text(stringResource(Res.string.settings_reset_title)) },
        text = { Text(stringResource(Res.string.settings_reset_message)) },
        confirmButton = {
            TextButton(onClick = actions.onConfirmReset) { Text(stringResource(Res.string.settings_reset_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissReset) { Text(stringResource(Res.string.settings_cancel)) }
        },
    )
}

private val PreviewState =
    SettingsUiState(
        isLoading = false,
        themeMode = ThemeMode.DARK,
        versionLabel = "v0.1.0 (1)",
        sourceNames = listOf("The Verge", "LWN"),
    )

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun SettingsScreenPreview() {
    Code7Theme(dynamicColor = false) { SettingsScreen(PreviewState, SettingsActions()) }
}

@Preview(name = "Unsupported dynamic color, light", showBackground = true)
@Preview(name = "Unsupported dynamic color, dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun SettingsScreenNoDynamicPreview() {
    Code7Theme(dynamicColor = false) {
        SettingsScreen(PreviewState.copy(dynamicColorSupported = false), SettingsActions())
    }
}

@Preview(name = "Reset dialog light", showBackground = true)
@Preview(name = "Reset dialog dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun SettingsResetDialogPreview() {
    Code7Theme(dynamicColor = false) { SettingsScreen(PreviewState.copy(confirmingReset = true), SettingsActions()) }
}
