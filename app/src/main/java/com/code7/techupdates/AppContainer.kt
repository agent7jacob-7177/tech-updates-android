package com.code7.techupdates

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.code7.techupdates.data.ArticleCache
import com.code7.techupdates.data.ArticlePrefetcher
import com.code7.techupdates.data.ArticleRepository
import com.code7.techupdates.data.FilePageSnapshots
import com.code7.techupdates.data.LearnerStore
import com.code7.techupdates.data.LibraryRepository
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.RoomLearnerStore
import com.code7.techupdates.data.StoryRepository
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.SettingsStore
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.work.PrefetchScheduler
import com.code7.techupdates.work.WorkManagerPrefetchScheduler
import kotlinx.coroutines.flow.first
import java.io.File

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** Manual DI: app-wide singletons, created lazily. The factory parameters are seams for UI tests. */
class AppContainer(
    context: Context,
    createHnApi: () -> HnApi = { HnApi() },
    createReaderApi: () -> ReaderApi = { ReaderApi() },
    createDatabase: (Context) -> AppDatabase = AppDatabase::create,
    createSettingsDataStore: (Context) -> DataStore<Preferences> = { it.settingsDataStore },
    createPageSnapshots: (Context) -> PageSnapshots = { FilePageSnapshots(File(it.filesDir, "feed_pages")) },
    createPrefetchScheduler: (Context) -> PrefetchScheduler = ::WorkManagerPrefetchScheduler,
) {
    private val appContext = context.applicationContext

    val hnApi: HnApi by lazy(createHnApi)
    val readerApi: ReaderApi by lazy(createReaderApi)
    val storyRepository: StoryRepository by lazy {
        StoryRepository(hnApi, snapshots = createPageSnapshots(appContext))
    }
    val database: AppDatabase by lazy { createDatabase(appContext) }
    val articleCache: ArticleCache by lazy { ArticleCache(database.articleDao()) }
    val articleRepository: ArticleRepository by lazy { ArticleRepository(readerApi, articleCache) }
    val learnerStore: LearnerStore by lazy { RoomLearnerStore(database) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(database, learnerStore) }
    val settings: SettingsStore by lazy { SettingsStore(createSettingsDataStore(appContext)) }
    val articlePrefetcher: ArticlePrefetcher by lazy {
        ArticlePrefetcher(
            feeds = storyRepository,
            articles = articleRepository,
            readIds = { libraryRepository.readIds().first() },
            cleanup = articleCache::cleanup,
        )
    }
    val prefetchScheduler: PrefetchScheduler by lazy { createPrefetchScheduler(appContext) }
}
