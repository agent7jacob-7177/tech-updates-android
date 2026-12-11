package com.code7.techupdates.ui.comments

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.comments_share
import com.code7.techupdates.resources.comments_title
import com.code7.techupdates.resources.ic_back
import com.code7.techupdates.resources.ic_share
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.ui.common.AdaptiveContainer
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// 52dp tall for the accessibility checks on API 35, see ReaderTopBar. The bar keeps Material's default height.
private val TouchTarget = DpSize(width = 48.dp, height = 52.dp)

/** Back, the screen's name, and share. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommentsTopBar(actions: CommentsActions) {
    val colors = MaterialTheme.colorScheme
    AdaptiveContainer { sideMargin ->
        TopAppBar(
            windowInsets = TopAppBarDefaults.windowInsets.add(WindowInsets(left = sideMargin, right = sideMargin)),
            title = {
                Text(
                    stringResource(Res.string.comments_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = actions.onBack,
                    modifier = Modifier.size(TouchTarget).testTag("comments-back"),
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_back),
                        stringResource(Res.string.icon_back),
                        tint = colors.onSurfaceVariant,
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = actions.onShare,
                    modifier = Modifier.size(TouchTarget).testTag("comments-share"),
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_share),
                        stringResource(Res.string.comments_share),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
        )
    }
}
