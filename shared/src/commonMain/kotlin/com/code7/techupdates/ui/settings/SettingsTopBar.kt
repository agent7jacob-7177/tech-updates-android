package com.code7.techupdates.ui.settings

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.nav_settings
import com.code7.techupdates.resources.settings_contact
import com.code7.techupdates.ui.common.AdaptiveContainer
import org.jetbrains.compose.resources.stringResource

/** [onContact] scrolls to the Contact us section: it must be easy to find (task 2349). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsTopBar(onContact: () -> Unit) {
    AdaptiveContainer { sideMargin ->
        TopAppBar(
            windowInsets =
                TopAppBarDefaults.windowInsets.add(
                    WindowInsets(left = sideMargin, right = sideMargin),
                ),
            title = {
                Text(
                    stringResource(Res.string.nav_settings),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            },
            actions = {
                TextButton(onClick = onContact, modifier = Modifier.testTag("settings-contact")) {
                    Text(stringResource(Res.string.settings_contact))
                }
            },
        )
    }
}
