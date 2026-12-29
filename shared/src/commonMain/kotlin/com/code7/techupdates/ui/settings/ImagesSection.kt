package com.code7.techupdates.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.settings_images_note
import com.code7.techupdates.resources.settings_images_wifi_only
import com.code7.techupdates.resources.settings_images_wifi_only_summary
import com.code7.techupdates.resources.settings_section_images
import com.code7.techupdates.resources.settings_show_images
import com.code7.techupdates.resources.settings_show_images_summary
import org.jetbrains.compose.resources.stringResource

/** "Images" card: whether story pictures show, and whether only on an unmetered network. */
@Composable
internal fun ImagesSection(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    SectionLabel(stringResource(Res.string.settings_section_images))
    SettingsCard(CardIndex.IMAGES) {
        SwitchRow(
            title = stringResource(Res.string.settings_show_images),
            summary = stringResource(Res.string.settings_show_images_summary),
            checked = state.showImages,
            onChange = selecting(actions.onShowImagesChange),
            modifier = Modifier.testTag("settings-show-images"),
        )
        CardDivider()
        SwitchRow(
            title = stringResource(Res.string.settings_images_wifi_only),
            summary = stringResource(Res.string.settings_images_wifi_only_summary),
            checked = state.imagesWifiOnly,
            enabled = state.showImages,
            onChange = selecting(actions.onImagesWifiOnlyChange),
            modifier = Modifier.testTag("settings-images-wifi-only"),
        )
        CardDivider()
        Text(
            stringResource(Res.string.settings_images_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}
