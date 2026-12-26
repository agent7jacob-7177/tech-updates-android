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
    /** Whether its stories load in the reader; null while not checked. See [storiesOpenInReader]. */
    val readsInApp: Boolean? = null,
) {
    companion object {
        const val HN_ID = "hn"

        /** The longest name a source is given, from its feed or by the user. */
        const val MAX_NAME_CHARS = 60

        const val VERGE_ID = "verge"
        const val CONVERSATION_ID = "conversation"

        /** Hacker News: on until the user switches it off or removes it, so a fresh install is not empty. */
        val HackerNews =
            Source(HN_ID, "Hacker News", "https://news.ycombinator.com", "", SourceKind.HN, enabled = true)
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

/** A story of a site's feed: no points, comments or discussion. */
val Story.isFeedStory: Boolean get() = sourceId != Source.HN_ID

/** Whether this source's stories open in the reader: the source's part of [opensInReader]. */
val Source.storiesOpenInReader: Boolean
    get() = id == Source.HN_ID || (!opensOnOwnSite(id, siteUrl) && readsInApp != false)

/**
 * The one rule for "does this story open in the reader" (docs/SOURCES_V2_PLAN.md). Hacker News: yes. The Verge and
 * The Conversation: no, also from a feed the user added. A source with [Source.readsInApp] false: no. Anything
 * else: yes.
 * [source] is the story's own, or null when it is gone (a saved story of a removed site).
 */
fun Story.opensInReader(source: Source?): Boolean =
    !isFeedStory ||
        (!opensOnOwnSite(sourceId, url) && source?.storiesOpenInReader != false)

/**
 * The sites whose stories never open in the reader, each as its source id and its domain. The Verge's feed terms
 * require the direct link. The Conversation's republishing guidelines (CC BY-ND, their page counter, images
 * licensed apart) are not met by a reader copy.
 */
private val OwnSiteOnly =
    mapOf(
        Source.VERGE_ID to "theverge.com",
        Source.CONVERSATION_ID to "theconversation.com",
    )

/** Whether [url] is on a domain of [OwnSiteOnly], or a subdomain of one. */
internal fun isOnOwnSiteOnlyDomain(url: String?): Boolean {
    val domain = domainOf(url)
    return OwnSiteOnly.values.any { domain == it || domain.endsWith(".$it") }
}

private fun opensOnOwnSite(
    sourceId: String,
    url: String?,
): Boolean = sourceId in OwnSiteOnly || isOnOwnSiteOnlyDomain(url)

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

/** Whether the lists, the For you search and the background download may ask Hacker News for stories. */
val List<Source>.hackerNewsOn: Boolean get() = any { it.id == Source.HN_ID && it.enabled }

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
