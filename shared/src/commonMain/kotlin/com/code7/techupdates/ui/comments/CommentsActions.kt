package com.code7.techupdates.ui.comments

import com.code7.techupdates.domain.ReportDraft

/** User actions of the comments screen. */
data class CommentsActions(
    val onBack: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onOpenStory: () -> Unit = {},
    val onOpenOnHn: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onToggle: (Long) -> Unit = {},
    /** Menu: opens the report dialog for a comment id. */
    val onReport: (Long) -> Unit = {},
    val onHide: (Long) -> Unit = {},
    val onBlock: (String) -> Unit = {},
    /** The "Show" action of a hidden comment's row. */
    val onShowHidden: (Long) -> Unit = {},
    val onDismissReport: () -> Unit = {},
    val onEmailReport: (ReportDraft) -> Unit = {},
    val onFlagReport: (ReportDraft) -> Unit = {},
)
