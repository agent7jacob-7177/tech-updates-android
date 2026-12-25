package com.code7.techupdates.data

import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import kotlinx.coroutines.flow.Flow

// Contracts of the sources feature (tasks 2486-2491); see "Sources" in docs/ARCHITECTURE.md.

/** How the last refreshes of a feed source went. */
data class SourceStatus(
    /** When the feed last answered; null if never. */
    val lastSuccessAtEpochSec: Long?,
    /** The last attempt failed; the stories from before are still shown. */
    val failing: Boolean,
)

enum class AddSourceResult { ADDED, ALREADY_ADDED, LIMIT_REACHED }

/** Which sources exist and which are on. */
interface SourceSettings {
    /** Hacker News, then the starter set in catalogue order, then added sites, oldest first. */
    val sources: Flow<List<Source>>

    /** By source id; a source never fetched has no entry. */
    val statuses: Flow<Map<String, SourceStatus>>

    suspend fun setEnabled(
        sourceId: String,
        enabled: Boolean,
    )

    /** Adds a user's site, switched on. At most [MAX_CUSTOM]. */
    suspend fun add(source: Source): AddSourceResult

    /** Added sites only; a blank [name] is ignored. */
    suspend fun rename(
        sourceId: String,
        name: String,
    )

    /** Added sites only; also drops the site's stored stories. */
    suspend fun remove(sourceId: String)

    companion object {
        const val MAX_CUSTOM = 20
    }
}

/** The stories of "My sites". */
interface FeedStories {
    /**
     * The sources that are on, newest first: feed stories, plus the Hacker News front page when Hacker
     * News is on (without hidden sites). The same address is listed once; the Hacker News entry wins.
     */
    val stories: Flow<List<Story>>

    /**
     * Fetches the sources that are due: never fetched, or last tried [REFRESH_AFTER_SEC] ago or more.
     * [force] ignores that age, but not a `Retry-After`. Fails only when every source tried failed.
     */
    suspend fun refresh(force: Boolean = false): Result<Unit>

    /** A stored feed story, or null (also for every Hacker News id). */
    suspend fun story(id: String): Story?

    companion object {
        const val REFRESH_AFTER_SEC = 30 * 60L
    }
}

sealed interface Discovery {
    /** [source] is ready for [SourceSettings.add]; [latest] holds at most 3 of the [storyCount] stories. */
    data class Found(
        val source: Source,
        val storyCount: Int,
        val latest: List<Story>,
    ) : Discovery

    /**
     * The site answered, but no usable feed was found on [host]. [unusableFeed]: there is a feed, but it has no
     * entry with a title and an https link.
     */
    data class NoFeed(
        val host: String,
        val unusableFeed: Boolean = false,
    ) : Discovery

    /** Not an https address (input without a scheme is read as https). */
    data object InvalidAddress : Discovery

    /** The address could not be loaded. */
    data class Failed(
        val reason: FeedFailure,
    ) : Discovery

    data class RateLimited(
        val retryAfterSec: Long?,
    ) : Discovery
}

/** Finds the feed of a site or feed address. */
interface SourceDiscovery {
    /** Never throws, except for cancellation. Adds nothing. */
    suspend fun discover(input: String): Discovery
}

/** Sites the user hid from the Hacker News lists, as [com.code7.techupdates.domain.domainOf] names. */
interface HiddenSites {
    /** Newest first. */
    val hidden: Flow<List<String>>

    suspend fun hide(domain: String)

    suspend fun show(domain: String)
}
