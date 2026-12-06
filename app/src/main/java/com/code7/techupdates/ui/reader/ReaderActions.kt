package com.code7.techupdates.ui.reader

/** User actions of the reader screen. */
data class ReaderActions(
    val onBack: () -> Unit = {},
    val onToggleLater: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onOpenInBrowser: () -> Unit = {},
    val onContinueOnSite: () -> Unit = {},
    val onOpenComments: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onReachedEnd: () -> Unit = {},
    /** Pull up past the end (or its accessibility action): mark read and go back to the list. */
    val onMarkReadAndClose: () -> Unit = {},
    /** Swipe down at the top: close the reader without marking read. */
    val onClose: () -> Unit = {},
)
