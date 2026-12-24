package com.code7.techupdates.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.AppLinks
import com.code7.techupdates.domain.CommentReport
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_open_external
import com.code7.techupdates.resources.settings_contact
import com.code7.techupdates.resources.settings_contact_email
import com.code7.techupdates.resources.settings_contact_email_action
import com.code7.techupdates.resources.settings_contact_intro
import com.code7.techupdates.resources.settings_contact_page
import com.code7.techupdates.resources.settings_open_link
import com.code7.techupdates.ui.theme.Code7Theme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Who makes the app and how to reach them. Google Play requires it to be easy to find (task 2349). */
@Composable
internal fun ContactSection(
    onSendMail: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionLabel(stringResource(Res.string.settings_contact))
        SettingsCard(CardIndex.CONTACT) {
            Text(
                stringResource(Res.string.settings_contact_intro),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            )
            CardDivider()
            // The address is on screen as text, so it can be read without a mail app.
            SettingsRow(
                title = stringResource(Res.string.settings_contact_email),
                summary = CommentReport.SUPPORT_EMAIL,
                modifier =
                    Modifier.testTag("settings-contact-email").clickable(
                        onClickLabel = stringResource(Res.string.settings_contact_email_action),
                        role = Role.Button,
                    ) { onSendMail("mailto:${CommentReport.SUPPORT_EMAIL}") },
            ) {
                RowIcon(painterResource(Res.drawable.ic_open_external))
            }
            CardDivider()
            SettingsRow(
                title = stringResource(Res.string.settings_contact_page),
                summary = AppLinks.SUPPORT_PAGE.removePrefix("https://").removeSuffix("/"),
                modifier =
                    Modifier.testTag("settings-contact-page").clickable(
                        onClickLabel = stringResource(Res.string.settings_open_link),
                        role = Role.Button,
                    ) { onOpenLink(AppLinks.SUPPORT_PAGE) },
            ) {
                RowIcon(painterResource(Res.drawable.ic_open_external))
            }
        }
    }
}

@Preview
@Composable
private fun ContactSectionPreview() {
    Code7Theme(dynamicColor = false) {
        Surface { Column(Modifier.padding(16.dp)) { ContactSection(onSendMail = {}, onOpenLink = {}) } }
    }
}
