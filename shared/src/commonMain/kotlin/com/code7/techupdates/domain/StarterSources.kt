package com.code7.techupdates.domain

/** The starter set offered in Sources (docs/SOURCES_PLAN.md), suggested until the user follows them. */
object StarterSources {
    /**
     * The blogs of the app's maker. Bundled like the starter set, but followed and on until the user says
     * otherwise, so a source added by an update shows up once on existing installs too.
     */
    val makers: List<Source> =
        listOf(
            starter(
                "jacobbennyjohn",
                "Jacob Benny John",
                "https://jacobbennyjohn.com",
                "https://jacobbennyjohn.com/blog/feed.xml",
                enabled = true,
            ),
            starter(
                "agent7",
                "Agent 7",
                "https://agent7jacob.com",
                "https://agent7jacob.com/blog/feed.xml",
                enabled = true,
            ),
        )

    val all: List<Source> =
        listOf(
            starter(
                Source.VERGE_ID,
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
                Source.CONVERSATION_ID,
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
        enabled: Boolean = false,
    ) = Source(id, name, siteUrl, feedUrl, SourceKind.STARTER, enabled)
}
