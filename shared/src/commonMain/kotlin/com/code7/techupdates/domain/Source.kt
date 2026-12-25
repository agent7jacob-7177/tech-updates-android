package com.code7.techupdates.domain

/** Where a source comes from: Hacker News, the bundled starter set, or added by the user. */
enum class SourceKind { HN, STARTER, CUSTOM }

/**
 * A site stories come from. [id] is lowercase letters, digits and `-` (it is part of feed story ids).
 * [feedUrl] is "" for Hacker News, which is read through its own API and never as a feed.
 */
data class Source(
    val id: String,
    val name: String,
    val siteUrl: String,
    val feedUrl: String,
    val kind: SourceKind,
    val enabled: Boolean,
) {
    companion object {
        const val HN_ID = "hn"

        /** The longest name a source is given, from its feed or by the user. */
        const val MAX_NAME_CHARS = 60

        /** Feed stories have no points; "For you" ranks each as if it had this many (popularity about 0.5). */
        const val FEED_NEUTRAL_POINTS = 30

        /** Hacker News: off in "My sites" until the user switches it on, like every bundled source. */
        val HackerNews =
            Source(HN_ID, "Hacker News", "https://news.ycombinator.com", "", SourceKind.HN, enabled = false)
    }
}

/** [name] cut to [Source.MAX_NAME_CHARS], never through the middle of an emoji or other surrogate pair. */
fun cappedName(name: String): String {
    val cut = name.take(Source.MAX_NAME_CHARS)
    return if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut
}

/** The fourth News tab, "My sites", is shown while a source besides Hacker News is on. */
fun List<Source>.showsMySites(): Boolean = any { it.enabled && it.kind != SourceKind.HN }

private object Ids {
    const val FEED_PREFIX = "f:"
    const val CUSTOM_PREFIX = "c-"
    val SourceId = Regex("[a-z0-9-]+")

    // FNV-1a, 64 bit.
    const val FNV_OFFSET = -3750763034362895579L // 0xcbf29ce484222325
    const val FNV_PRIME = 1099511628211L
    const val BYTE_MASK = 0xFFL
    const val HASH_DIGITS = 16
    const val HEX = 16
}

/** Whether [storyId] is a Hacker News item id (digits). Check this before asking Hacker News about a story. */
fun isHackerNews(storyId: String): Boolean = storyId.isNotEmpty() && storyId.all { it in '0'..'9' }

/** A feed story opens on its publisher's site: no reader, discussion or app page in between. */
val Story.opensOnSite: Boolean get() = sourceId != Source.HN_ID

/** `f:<sourceId>:<hash>`; [guidOrLink] is the entry's guid (Atom id), else its link. */
fun feedStoryId(
    sourceId: String,
    guidOrLink: String,
): String {
    require(Ids.SourceId.matches(sourceId)) { "Bad source id: $sourceId" }
    return "${Ids.FEED_PREFIX}$sourceId:${stableHash(guidOrLink)}"
}

/** The source of a story id: [Source.HN_ID], the `<sourceId>` of a feed id, or null for anything else. */
fun sourceIdOfStory(storyId: String): String? =
    when {
        isHackerNews(storyId) -> {
            Source.HN_ID
        }

        storyId.startsWith(Ids.FEED_PREFIX) -> {
            storyId.removePrefix(Ids.FEED_PREFIX).substringBefore(':', "").takeIf { Ids.SourceId.matches(it) }
        }

        else -> {
            null
        }
    }

/** The id of a user-added source; the same feed address always gives the same id. */
fun customSourceId(feedUrl: String): String = Ids.CUSTOM_PREFIX + stableHash(feedUrl)

/** 64-bit FNV-1a of the UTF-8 bytes, as 16 hex digits. Ids are stored, so this must never change. */
private fun stableHash(text: String): String =
    text
        .encodeToByteArray()
        .fold(Ids.FNV_OFFSET) { hash, byte -> (hash xor (byte.toLong() and Ids.BYTE_MASK)) * Ids.FNV_PRIME }
        .toULong()
        .toString(Ids.HEX)
        .padStart(Ids.HASH_DIGITS, '0')
