package com.code7.techupdates.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex

/** Raised above the comments target (zIndex), the title wins the hit test where they overlap. */
internal actual fun Modifier.opensStory(
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
): Modifier =
    zIndex(1f).combinedClickable(
        interactionSource = null,
        indication = null,
        onLongClick = onLongPress,
        onClick = onOpen,
    )
