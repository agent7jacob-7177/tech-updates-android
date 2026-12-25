package com.code7.techupdates.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.opensOnSite
import com.code7.techupdates.domain.safeUrl
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_bookmark
import com.code7.techupdates.resources.ic_bookmark_filled
import com.code7.techupdates.resources.ic_hide
import com.code7.techupdates.resources.ic_share
import com.code7.techupdates.resources.reader_share
import com.code7.techupdates.resources.reader_share_chooser
import com.code7.techupdates.resources.story_menu_hide
import com.code7.techupdates.resources.story_menu_hide_detail
import com.code7.techupdates.resources.story_menu_open
import com.code7.techupdates.resources.swipe_read_later
import com.code7.techupdates.resources.swipe_remove_later
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.reader.hnLink
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The [StoryMenu] of a list of [cards]: call the result with the id of the pressed story. The menu closes when
 * its story leaves the list.
 */
@Composable
fun rememberStoryMenu(
    cards: List<StoryCardUi>,
    onToggleLater: (Story) -> Unit,
    onHideSite: (String) -> Unit,
): (String) -> Unit {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    cards.firstOrNull { it.story.id == openId }?.let { card ->
        StoryMenu(card, { openId = null }, { onToggleLater(card.story) }, onHideSite)
    }
    return remember { { id -> openId = id } }
}

/**
 * What a press and hold on a story offers. "Hide stories from <site>" is for Hacker News stories with a link: a
 * website the user added or switched on has its own switch, and a post without a link is on no site.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StoryMenu(
    card: StoryCardUi,
    onDismiss: () -> Unit,
    onToggleLater: () -> Unit,
    onHideSite: (String) -> Unit,
) {
    val story = card.story
    val site = if (story.opensOnSite) "" else domainOf(story.url)
    val platform = rememberPlatformActions()
    val chooser = stringResource(Res.string.reader_share_chooser)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Row(
                Modifier.padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Favicon(url = card.faviconUrl, domain = card.domain)
                Text(
                    story.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MenuItem(
                if (card.isSaved) Res.drawable.ic_bookmark_filled else Res.drawable.ic_bookmark,
                stringResource(if (card.isSaved) Res.string.swipe_remove_later else Res.string.swipe_read_later),
            ) {
                onDismiss()
                onToggleLater()
            }
            MenuItem(Res.drawable.ic_share, stringResource(Res.string.reader_share)) {
                onDismiss()
                val link = safeUrl(story.url) ?: hnLink(story.id)
                platform.shareText(story.title, "${story.title}\n$link", chooser)
            }
            if (site.isNotEmpty()) {
                MenuItem(
                    Res.drawable.ic_hide,
                    stringResource(Res.string.story_menu_hide, site),
                    stringResource(Res.string.story_menu_hide_detail),
                ) {
                    onDismiss()
                    onHideSite(site)
                }
            }
        }
    }
}

@Composable
private fun MenuItem(
    icon: DrawableResource,
    label: String,
    detail: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal class MenuSemantics(
    val label: String,
    val action: CustomAccessibilityAction,
)

/** The press and hold, also as a named action: not every screen reader offers a long press. */
@Composable
internal fun menuSemantics(onLongPress: (() -> Unit)?): MenuSemantics? {
    val label = stringResource(Res.string.story_menu_open)
    return onLongPress?.let {
        MenuSemantics(
            label,
            CustomAccessibilityAction(label) {
                it()
                true
            },
        )
    }
}
