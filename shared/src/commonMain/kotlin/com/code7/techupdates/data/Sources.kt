package com.code7.techupdates.data

import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.isFeedStory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Contracts of the sources feature (tasks 2486-2491); see "Sources" in docs/ARCHITECTURE.md.

/** How the last refreshes of a feed source went. */
data class SourceStatus(
    /** When the feed last answered; null if never. */
    val lastSuccessAtEpochSec: Long?,
    /** The last attempt failed; the stories from before are still shown. */
    val failing: Boolean,
)

enum class AddSourceResult { ADDED, ALREADY_ADDED, LIMIT_REACHED }

/**
 * Which sources exist, which the user follows and which are on. Bundled sources are Hacker News, the maker's
 * blogs ([com.code7.techupdates.domain.StarterSources.makers]) and the starter set.
 */
interface SourceSettings {
    /**
     * Every source there is: Hacker News, the maker's blogs, then the starter set in catalogue order, then added
     * sites, oldest first. A removed bundled source is in it, off; a maker's blog that the user had added as
     * their own site is listed only as theirs. For names and for what is on.
     */
    val sources: Flow<List<Source>>

    /**
     * The sources the user follows, on or off, in the order of [sources]: Hacker News and the maker's blogs until
     * removed, starters the user has switched or restored and not removed, and every added site.
     */
    val followed: Flow<List<Source>>

    /** Bundled sources that are not followed, in the order of [sources]; on a fresh install the starters. */
    val suggested: Flow<List<Source>>

    /** By source id; a source never fetched has no entry. */
    val statuses: Flow<Map<String, SourceStatus>>

    /** Switching a suggested source on follows it; switching it off changes nothing. */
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

    /**
     * Stops following any source and drops its stored stories. An added site is forgotten; a bundled one
     * becomes [suggested]. Saved and read stories stay.
     */
    suspend fun remove(sourceId: String)

    /** Follows a suggested bundled source again, switched on. Changes nothing for any other. */
    suspend fun restore(sourceId: String)

    /** Stores whether a source's stories load in the reader; null is "not checked". */
    suspend fun setReadsInApp(
        sourceId: String,
        readsInApp: Boolean?,
    )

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

    /**
     * The stored stories of the websites that are on, newest first, without Hacker News and without removing
     * repeated addresses: what Top, Latest and This week mix with the Hacker News pages.
     */
    val siteStories: Flow<List<Story>> get() = stories.map { list -> list.filter { it.isFeedStory } }

    /** [refresh] for the websites alone: Hacker News is not asked. */
    suspend fun refreshSites(force: Boolean = false): Result<Unit> = refresh(force)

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

/** What asking the reader for a site's newest stories said. */
enum class SiteCheckResult { READABLE, REFUSED, UNKNOWN }

/** "Do this site's stories load in the app?" Implemented by task V4 (2617); see docs/ARCHITECTURE.md. */
interface SiteCheck {
    /** For a site not added yet: tries at most the first two of [storyUrls] (newest first). Stores nothing. */
    suspend fun check(storyUrls: List<String>): SiteCheckResult

    /**
     * "Check again" for a followed site: tries its newest stored stories and stores READABLE or REFUSED with
     * [SourceSettings.setReadsInApp]; UNKNOWN keeps what was stored.
     */
    suspend fun recheck(sourceId: String): SiteCheckResult
}

/** Sites the user hid from the Hacker News lists, as [com.code7.techupdates.domain.domainOf] names. */
interface HiddenSites {
    /** Newest first. */
    val hidden: Flow<List<String>>

    suspend fun hide(domain: String)

    suspend fun show(domain: String)
}
