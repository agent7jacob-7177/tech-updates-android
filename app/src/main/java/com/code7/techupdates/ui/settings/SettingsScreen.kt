package com.code7.techupdates.ui.settings

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.R
import com.code7.techupdates.domain.Density
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.common.openInBrowser
import com.code7.techupdates.ui.theme.Code7Theme

private val ThemeMode.labelRes: Int
    get() =
        when (this) {
            ThemeMode.SYSTEM -> R.string.settings_theme_system_short
            ThemeMode.LIGHT -> R.string.settings_theme_light
            ThemeMode.DARK -> R.string.settings_theme_dark
        }

private val Density.labelRes: Int
    get() =
        when (this) {
            Density.COMFORTABLE -> R.string.settings_density_comfortable
            Density.COMPACT -> R.string.settings_density_compact
        }

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                SettingsEvent.LearningReset -> {
                    snackbarHostState.showSnackbar(resources.getString(R.string.settings_reset_done))
                }
            }
        }
    }
    val actions =
        remember(viewModel, context) {
            SettingsActions(
                onSelectTheme = viewModel::selectTheme,
                onDynamicColorChange = viewModel::setDynamicColor,
                onSelectDensity = viewModel::selectDensity,
                onBackgroundDownloadChange = viewModel::setBackgroundDownload,
                onMobileDataChange = viewModel::setDownloadOnMobileData,
                onRequestReset = viewModel::requestReset,
                onDismissReset = viewModel::dismissReset,
                onConfirmReset = viewModel::confirmReset,
                onOpenLink = context::openInBrowser,
            )
        }
    SettingsScreen(state, actions, snackbarHostState)
}

/** Order the cards rise in. */
internal object CardIndex {
    const val APPEARANCE = 0
    const val DOWNLOADS = 1
    const val FOR_YOU = 2
    const val ABOUT = 3
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.nav_settings),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            if (!state.isLoading) {
                AppearanceSection(state, actions)
                DownloadsSection(state, actions)
            }
            ForYouSection(actions.onRequestReset)
            AboutSection(state.versionLabel, actions.onOpenLink)
        }
    }
    if (state.confirmingReset) ResetDialog(actions)
}

@Composable
private fun AppearanceSection(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    SectionLabel(stringResource(R.string.settings_section_appearance))
    SettingsCard(CardIndex.APPEARANCE) {
        ChoiceBlock(
            title = stringResource(R.string.settings_theme),
            items = ThemeMode.entries.map { stringResource(it.labelRes) },
            selected = state.themeMode.ordinal,
            onSelect = { actions.onSelectTheme(ThemeMode.entries[it]) },
        )
        CardDivider()
        DynamicColorRow(state, actions.onDynamicColorChange)
        CardDivider()
        ChoiceBlock(
            title = stringResource(R.string.settings_density),
            items = Density.entries.map { stringResource(it.labelRes) },
            selected = state.density.ordinal,
            onSelect = { actions.onSelectDensity(Density.entries[it]) },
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
        title = stringResource(R.string.settings_dynamic_color),
        summary =
            stringResource(
                if (supported) R.string.settings_dynamic_color_summary else R.string.settings_dynamic_color_unsupported,
            ),
        modifier =
            Modifier.toggleable(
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
    SectionLabel(stringResource(R.string.settings_section_downloads))
    SettingsCard(CardIndex.DOWNLOADS) {
        SwitchRow(
            title = stringResource(R.string.settings_background_download),
            summary = stringResource(R.string.settings_background_download_summary),
            checked = state.backgroundDownload,
            onChange = actions.onBackgroundDownloadChange,
        )
        CardDivider()
        SwitchRow(
            title = stringResource(R.string.settings_mobile_data),
            summary = stringResource(R.string.settings_mobile_data_summary),
            checked = state.backgroundDownload && state.downloadOnMobileData,
            enabled = state.backgroundDownload,
            onChange = actions.onMobileDataChange,
        )
    }
}

@Composable
private fun ForYouSection(onRequestReset: () -> Unit) {
    SectionLabel(stringResource(R.string.settings_section_for_you))
    SettingsCard(CardIndex.FOR_YOU) {
        SettingsRow(
            title = stringResource(R.string.settings_reset_row),
            summary = stringResource(R.string.settings_reset_row_summary),
            modifier = Modifier.clickable(role = Role.Button, onClick = onRequestReset),
        ) {
            RowIcon(rememberVectorPainter(ChevronIcon))
        }
    }
}

@Composable
private fun ResetDialog(actions: SettingsActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissReset,
        title = { Text(stringResource(R.string.settings_reset_title)) },
        text = { Text(stringResource(R.string.settings_reset_message)) },
        confirmButton = {
            TextButton(onClick = actions.onConfirmReset) { Text(stringResource(R.string.settings_reset_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissReset) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}

private val PreviewState = SettingsUiState(isLoading = false, themeMode = ThemeMode.DARK, versionLabel = "v0.1.0 (1)")

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsScreenPreview() {
    Code7Theme(dynamicColor = false) { SettingsScreen(PreviewState, SettingsActions()) }
}

@Preview(name = "Unsupported dynamic color, light", showBackground = true)
@Preview(name = "Unsupported dynamic color, dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsScreenNoDynamicPreview() {
    Code7Theme(dynamicColor = false) {
        SettingsScreen(PreviewState.copy(dynamicColorSupported = false), SettingsActions())
    }
}

@Preview(name = "Reset dialog light", showBackground = true)
@Preview(name = "Reset dialog dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsResetDialogPreview() {
    Code7Theme(dynamicColor = false) { SettingsScreen(PreviewState.copy(confirmingReset = true), SettingsActions()) }
}
