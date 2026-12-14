package com.code7.techupdates.domain

/** How a comment is shown, given what the user hid or blocked (task 1116, App Store guideline 1.2). */
enum class CommentMask {
    /** Shown as usual. */
    NONE,

    /** The user hid (or reported) this comment: a collapsed "Comment hidden" row with "Show". */
    HIDDEN,

    /** Its author is blocked: a "Comment from a blocked user" row. */
    BLOCKED,
}

/** What the "Report comment" dialog is about; [excerpt] is the start of the comment as plain text. */
data class ReportDraft(
    val storyId: String,
    val commentId: Long,
    val author: String?,
    val excerpt: String,
) {
    /** The comment on Hacker News, where it can be flagged. */
    val hnUrl: String get() = CommentReport.hnItemUrl(commentId)

    /** A pre-filled e-mail to [CommentReport.SUPPORT_EMAIL]. */
    val mailto: String get() = CommentReport.mailto(this)
}

object CommentReport {
    const val SUPPORT_EMAIL = "support@agent7jacob.com"

    /** How much of the comment goes into the report. */
    const val EXCERPT_LENGTH = 200

    fun hnItemUrl(commentId: Long): String = "https://news.ycombinator.com/item?id=$commentId"

    /** The first [EXCERPT_LENGTH] characters of the comment's text (HN HTML), without cutting a surrogate pair. */
    fun excerptOf(html: String?): String {
        val text = parseHnHtml(html).text.trim()
        if (text.length <= EXCERPT_LENGTH) return text
        val cut = if (text[EXCERPT_LENGTH - 1].isHighSurrogate()) EXCERPT_LENGTH - 1 else EXCERPT_LENGTH
        return text.take(cut)
    }

    fun mailto(draft: ReportDraft): String {
        val subject = "Report comment ${draft.commentId}"
        val body =
            listOf(
                "Story id: ${draft.storyId}",
                "Comment id: ${draft.commentId}",
                "Author: ${draft.author ?: "(unknown)"}",
                draft.hnUrl,
                "",
                draft.excerpt,
            ).joinToString("\n")
        return "mailto:$SUPPORT_EMAIL?subject=${mailEncode(subject)}&body=${mailEncode(body)}"
    }

    /** Percent-encoding for a `mailto:` query: spaces must be `%20`, since mail apps keep a `+` as a plus. */
    private fun mailEncode(value: String) = urlEncode(value).replace("+", "%20")
}

/** Accepts only the support address as a `mailto:` link, so the OS handler never gets anything else. */
fun safeMailto(url: String?): String? =
    url?.takeIf {
        it.startsWith("mailto:${CommentReport.SUPPORT_EMAIL}?") ||
            it == "mailto:${CommentReport.SUPPORT_EMAIL}"
    }
