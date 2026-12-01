package com.code7.techupdates.ui.feed

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.R
import com.code7.techupdates.ui.theme.Code7Theme

private val SnackbarShape = RoundedCornerShape(14.dp)

private data class UndoVisuals(
    override val message: String,
    override val actionLabel: String,
    @param:DrawableRes val icon: Int,
) : SnackbarVisuals {
    override val duration = SnackbarDuration.Short
    override val withDismissAction = false
}

/** Shows [message] with an Undo button; true when the user pressed it. */
internal suspend fun SnackbarHostState.showUndo(
    message: String,
    undoLabel: String,
    @DrawableRes icon: Int,
): Boolean = showSnackbar(UndoVisuals(message, undoLabel, icon)) == SnackbarResult.ActionPerformed

/** Snackbars of the feed, For you and the library. */
@Composable
internal fun UndoSnackbarHost(hostState: SnackbarHostState) {
    SnackbarHost(hostState) { data ->
        UndoSnackbar(data.visuals, onAction = data::performAction)
    }
}

@Composable
private fun UndoSnackbar(
    visuals: SnackbarVisuals,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.labelLarge
    Snackbar(
        modifier =
            Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .border(1.dp, colors.outlineVariant, SnackbarShape),
        shape = SnackbarShape,
        containerColor = colors.surfaceContainer,
        contentColor = colors.onSurface,
        action =
            visuals.actionLabel?.let { label ->
                {
                    TextButton(onClick = onAction) {
                        Text(label, style = textStyle, fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                }
            },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            if (visuals is UndoVisuals) {
                Icon(
                    painterResource(visuals.icon),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(visuals.message, style = textStyle, fontWeight = FontWeight.Medium)
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun UndoSnackbarPreview() {
    Code7Theme(dynamicColor = false) {
        UndoSnackbar(UndoVisuals("Saved to Read later", "Undo", R.drawable.ic_bookmark_filled), onAction = {})
    }
}
