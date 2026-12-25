package com.code7.techupdates.domain

/** The starter set offered in Sources (docs/SOURCES_PLAN.md), all off until the user switches them on. */
object StarterSources {
    val all: List<Source> =
        listOf(
            starter(
                "verge",
                "The Verge",
                "https://www.theverge.com",
                "https://www.theverge.com/rss/index.xml",
            ),
            starter(
                "lobsters",
                "Lobsters",
                "https://lobste.rs",
                "https://lobste.rs/rss",
            ),
            starter(
                "lwn",
                "LWN",
                "https://lwn.net",
                "https://lwn.net/headlines/rss",
            ),
            starter(
                "eff",
                "EFF",
                "https://www.eff.org",
                "https://www.eff.org/rss/updates.xml",
            ),
            starter(
                "conversation",
                "The Conversation",
                "https://theconversation.com/us/technology",
                "https://theconversation.com/us/technology/articles.atom",
            ),
            starter(
                "nasa",
                "NASA",
                "https://www.nasa.gov",
                "https://www.nasa.gov/feed/",
            ),
        )

    private fun starter(
        id: String,
        name: String,
        siteUrl: String,
        feedUrl: String,
    ) = Source(id, name, siteUrl, feedUrl, SourceKind.STARTER, enabled = false)
}
