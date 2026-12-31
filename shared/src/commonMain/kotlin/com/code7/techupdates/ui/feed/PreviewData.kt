package com.code7.techupdates.ui.feed

import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.Topic

/** Sample stories with a fixed clock, for previews and UI tests. */
internal object PreviewData {
    const val NOW = 1_795_822_000L

    val cards =
        listOf(
            StoryCardUi(
                story =
                    Story(
                        "1",
                        "Anthropic releases a new Claude model with longer context",
                        "https://www.anthropic.com/news",
                        "pg",
                        512,
                        230,
                        NOW - 3_600,
                        null,
                    ),
                domain = "anthropic.com",
                topic = FeedTopic.builtIn(Topic.AI, visible = true),
                excerpt = "",
                isSaved = true,
            ),
            StoryCardUi(
                story =
                    Story(
                        "2",
                        "Ask HN: How do you keep up with Rust compiler changes?",
                        null,
                        "dang",
                        87,
                        1,
                        NOW - 86_400,
                        "<p>I maintain a few crates &amp; keep missing breaking changes.</p>",
                    ),
                domain = StoryCardUi.FALLBACK_DOMAIN,
                topic = FeedTopic.builtIn(Topic.PROGRAMMING, visible = true),
                excerpt = "I maintain a few crates & keep missing breaking changes.",
                isSaved = false,
            ),
        )
}
