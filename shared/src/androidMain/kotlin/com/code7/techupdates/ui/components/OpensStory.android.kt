package com.code7.techupdates.ui.components

import androidx.compose.ui.Modifier

internal actual fun Modifier.opensStory(
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
): Modifier = this
