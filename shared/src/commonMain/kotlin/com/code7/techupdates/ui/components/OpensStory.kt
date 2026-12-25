package com.code7.techupdates.ui.components

import androidx.compose.ui.Modifier

/**
 * Makes a story row's title open the story even where the comments button's 48dp touch target reaches up
 * over it (see [StoryRow]). Android's hit testing already behaves as designed and is left alone (no-op there);
 * on iOS the title is raised above that target.
 */
internal expect fun Modifier.opensStory(
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)? = null,
): Modifier
