package com.code7.techupdates.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex

/** Raised above the comments target (zIndex), the title wins the hit test where they overlap. */
internal actual fun Modifier.opensStory(onOpen: () -> Unit): Modifier =
    zIndex(1f).clickable(interactionSource = null, indication = null, onClick = onOpen)
