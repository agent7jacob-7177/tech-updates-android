package com.code7.techupdates.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.AppLinks
import com.code7.techupdates.R
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.meta

@Composable
internal fun AboutSection(
    versionLabel: String,
    onOpenLink: (String) -> Unit,
) {
    SectionLabel(stringResource(R.string.settings_section_about))
    SettingsCard(CardIndex.ABOUT) {
        LinkRow(stringResource(R.string.settings_source)) { onOpenLink(AppLinks.SOURCE_REPO) }
        CardDivider()
        LinkRow(stringResource(R.string.settings_privacy)) { onOpenLink(AppLinks.PRIVACY_POLICY) }
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        stringResource(R.string.settings_attribution),
        style = MaterialTheme.typography.bodySmall,
        color = muted,
        modifier = Modifier.padding(horizontal = 2.dp).padding(top = 10.dp),
    )
    Text(
        stringResource(R.string.settings_version_footer, versionLabel),
        style = MaterialTheme.typography.meta,
        color = muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    )
}

@Composable
private fun LinkRow(
    title: String,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = title,
        modifier =
            Modifier.clickable(
                onClickLabel = stringResource(R.string.settings_open_link),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        RowIcon(painterResource(R.drawable.ic_open_external))
    }
}

@Preview
@Composable
private fun AboutSectionPreview() {
    Code7Theme(dynamicColor = false) {
        Surface { Column(Modifier.padding(16.dp)) { AboutSection("v0.1.0 (1)", onOpenLink = {}) } }
    }
}
