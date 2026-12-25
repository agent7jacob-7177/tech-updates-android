package com.code7.techupdates.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.sources_names_separator
import com.code7.techupdates.resources.sources_none_on
import com.code7.techupdates.resources.sources_section_news
import com.code7.techupdates.resources.sources_title
import org.jetbrains.compose.resources.stringResource

/** The way to the Sources screen; the line under it names the sources that are on. */
@Composable
internal fun NewsSection(
    sourceNames: List<String>,
    onOpenSources: () -> Unit,
) {
    SectionLabel(stringResource(Res.string.sources_section_news))
    SettingsCard(CardIndex.SOURCES) {
        SettingsRow(
            title = stringResource(Res.string.sources_title),
            summary =
                sourceNames
                    .joinToString(stringResource(Res.string.sources_names_separator))
                    .ifEmpty { stringResource(Res.string.sources_none_on) },
            modifier = Modifier.testTag("settings-sources").clickable(role = Role.Button, onClick = onOpenSources),
        ) {
            RowIcon(rememberVectorPainter(ChevronIcon))
        }
    }
}
