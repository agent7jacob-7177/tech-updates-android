package com.code7.techupdates.data.remote

// The collected fields as the contract's types: https links only, entries need a title and a link.

internal fun parsedFeed(
    format: FeedFormat?,
    channel: FeedDraft,
    items: List<FeedDraft>,
    documentUrl: String,
): ParsedFeed =
    ParsedFeed(
        title = channel["title"].orEmpty(),
        siteUrl = linkOf(channel, documentUrl),
        entries = items.mapNotNull { entry(format, it, channel, documentUrl) },
    )

private fun linkOf(
    draft: FeedDraft,
    documentUrl: String,
): String? {
    val key = if (draft["link"] != null) "link" else "otherLink"
    return draft[key]?.let { httpsUrl(it, draft["$key.base"] ?: documentUrl) }
}

/** RSS without a `<link>`: a guid is a permanent link unless it says it is not. */
private fun permalinkOf(
    format: FeedFormat?,
    draft: FeedDraft,
    documentUrl: String,
): String? {
    val hasLink = draft["link"] != null || draft["otherLink"] != null
    val guid = draft["guid"]?.takeIf { format == FeedFormat.RSS && draft["opaque"] == null && !hasLink }
    return guid?.takeIf { it.startsWith("https://") }?.let { httpsUrl(it, documentUrl) }
}

private fun entry(
    format: FeedFormat?,
    draft: FeedDraft,
    channel: FeedDraft,
    documentUrl: String,
): FeedEntry? {
    val title = draft["title"]
    val link = linkOf(draft, documentUrl) ?: permalinkOf(format, draft, documentUrl)
    if (title == null || link == null) return null
    // Only Atom lets the feed's author stand for an entry that names none.
    val feedAuthor = channel["author"].takeIf { format == FeedFormat.ATOM }
    return FeedEntry(
        guid = if (format == FeedFormat.RDF) draft["about"] else draft["guid"],
        title = title,
        link = link,
        author = draft["creator"] ?: draft["author"] ?: feedAuthor.orEmpty(),
        publishedAtEpochSec = parseFeedDate(draft["published"]) ?: parseFeedDate(draft["date"]),
    )
}
