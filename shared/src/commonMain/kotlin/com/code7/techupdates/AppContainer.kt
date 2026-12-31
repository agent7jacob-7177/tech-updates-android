package com.code7.techupdates

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.code7.techupdates.data.ArticleCache
import com.code7.techupdates.data.ArticlePrefetcher
import com.code7.techupdates.data.ArticleRepository
import com.code7.techupdates.data.CommentModeration
import com.code7.techupdates.data.DataStoreTopicSettings
import com.code7.techupdates.data.DefaultTopicPreview
import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.FeedStoryRepository
import com.code7.techupdates.data.HeroImageRepository
import com.code7.techupdates.data.HeroImageSource
import com.code7.techupdates.data.HiddenSites
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.LibraryRepository
import com.code7.techupdates.data.NetworkStatus
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.ReaderSiteCheck
import com.code7.techupdates.data.RoomCommentModeration
import com.code7.techupdates.data.RoomLearnerStore
import com.code7.techupdates.data.SiteCheck
import com.code7.techupdates.data.SourceDiscovery
import com.code7.techupdates.data.SourceDiscoveryService
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.StoryRepository
import com.code7.techupdates.data.TopicPreview
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.data.imagesAllowedFlow
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.SettingsStore
import com.code7.techupdates.data.readableBySite
import com.code7.techupdates.data.remote.FeedApi
import com.code7.techupdates.data.remote.FeedFetcher
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.PageImageApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.data.remote.feedUserAgent
import com.code7.techupdates.domain.hackerNewsOn
import com.code7.techupdates.work.PrefetchScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Manual DI: app-wide singletons, created lazily. Each platform passes its storage and scheduler
 * (Android: `androidAppContainer(context)` in `:app`; iOS: `iosAppContainer()`); the factories are also
 * seams for UI tests.
 */
class AppContainer(
    createDatabase: () -> AppDatabase,
    createSettingsDataStore: () -> DataStore<Preferences>,
    createPageSnapshots: () -> PageSnapshots,
    createPrefetchScheduler: () -> PrefetchScheduler,
    createNetworkStatus: () -> NetworkStatus,
    createHnApi: () -> HnApi = { HnApi() },
    createReaderApi: () -> ReaderApi = { ReaderApi() },
    createPageImageApi: () -> PageImageApi = { PageImageApi() },
    /** Shown in Settings, e.g. "v0.1.0 (1)" (see [versionLabel]). */
    val versionLabel: String = "",
    createFeedApi: (() -> FeedFetcher)? = null,
) {
    val hnApi: HnApi by lazy(createHnApi)
    val readerApi: ReaderApi by lazy(createReaderApi)
    val storyRepository: StoryRepository by lazy {
        StoryRepository(
            hnApi,
            snapshots = createPageSnapshots(),
            hackerNewsOn = { sourceSettings.sources.first().hackerNewsOn },
        )
    }
    val database: AppDatabase by lazy(createDatabase)
    private val feedFetcher: FeedFetcher by lazy {
        createFeedApi?.invoke() ?: FeedApi(userAgent = feedUserAgent(versionLabel))
    }
    private val feedStoryRepository: FeedStoryRepository by lazy {
        FeedStoryRepository(database, feedFetcher, storyRepository)
    }

    /** Finds the feed of a website the user wants to add. */
    val sourceDiscovery: SourceDiscovery by lazy { SourceDiscoveryService(feedFetcher) }

    /** "Do this site's stories load in the app?", while adding a site and for "Check again". */
    val siteCheck: SiteCheck by lazy {
        ReaderSiteCheck(
            page = readerApi::page,
            settings = sourceSettings,
            storedUrls = { id ->
                database
                    .feedItemDao()
                    .forSource(id)
                    .sortedByDescending { it.publishedAt }
                    .map { it.url }
            },
        )
    }

    /** For work that must finish after the screen that started it has closed. */
    val backgroundScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    /** Which sources are on, their stories ("My sites") and the hidden sites: one object. */
    val sourceSettings: SourceSettings get() = feedStoryRepository
    val feedStories: FeedStories get() = feedStoryRepository
    val hiddenSites: HiddenSites get() = feedStoryRepository
    val articleCache: ArticleCache by lazy { ArticleCache(database.articleDao()) }
    val articleRepository: ArticleRepository by lazy { ArticleRepository(readerApi, articleCache) }
    private val heroImageRepository: HeroImageRepository by lazy {
        HeroImageRepository(createPageImageApi(), database.articleImageDao())
    }

    /** Preview pictures of articles (task 2106); the article page uses it through `LocalHeroImages`. */
    val heroImages: HeroImageSource get() = heroImageRepository
    val learnerStore: LearnerStore by lazy { RoomLearnerStore(database) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(database, learnerStore) }
    val commentModeration: CommentModeration by lazy { RoomCommentModeration(database) }

    /** One per file: the settings and the topics share it. */
    private val settingsDataStore: DataStore<Preferences> by lazy(createSettingsDataStore)
    val settings: SettingsStore by lazy { SettingsStore(settingsDataStore) }
    val topicSettings: TopicSettings by lazy { DataStoreTopicSettings(settingsDataStore) }

    /** What a new topic's keywords would bring ("Add a topic"). */
    val topicPreview: TopicPreview by lazy {
        DefaultTopicPreview(
            hnApi,
            siteHeadlines = { feedStories.siteStories.first() },
            hackerNewsOn = { sourceSettings.sources.first().hackerNewsOn },
        )
    }
    val articlePrefetcher: ArticlePrefetcher by lazy {
        ArticlePrefetcher(
            feeds = storyRepository,
            articles = articleRepository,
            readIds = { libraryRepository.readIds().first() },
            cleanup = {
                articleCache.cleanup()
                heroImageRepository.cleanup()
            },
            refreshSources = { feedStories.refresh() },
            hiddenSites = { hiddenSites.hidden.first() },
            siteStories = { readableBySite(sourceSettings.sources.first(), feedStories.siteStories.first()) },
        )
    }
    val networkStatus: NetworkStatus by lazy(createNetworkStatus)

    /** Whether story pictures may load now: "Show images", and on a metered network only when Wi-Fi only is off. */
    val imagesAllowed: Flow<Boolean> by lazy { imagesAllowedFlow(settings.images, networkStatus) }
    val prefetchScheduler: PrefetchScheduler by lazy(createPrefetchScheduler)
}

/** The running app's [AppContainer], set once at startup by the platform shell (ViewModel factories read it). */
object AppGraph {
    lateinit var container: AppContainer
}
