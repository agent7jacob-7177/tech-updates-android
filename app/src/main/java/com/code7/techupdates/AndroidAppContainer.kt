package com.code7.techupdates

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.code7.techupdates.data.FilePageSnapshots
import com.code7.techupdates.data.NetworkStatus
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.createAppDatabase
import com.code7.techupdates.data.remote.FeedFetcher
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.PageImageApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.work.PrefetchScheduler
import com.code7.techupdates.work.WorkManagerPrefetchScheduler
import kotlinx.io.files.Path
import java.io.File

/** Stored as `files/datastore/settings.preferences_pb`, as before the move to `:shared`. */
private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** The Android [AppContainer]: storage under the app's private directories, WorkManager for the background job. */
fun androidAppContainer(
    context: Context,
    createHnApi: () -> HnApi = { HnApi() },
    createReaderApi: () -> ReaderApi = { ReaderApi() },
    createPageImageApi: () -> PageImageApi = { PageImageApi() },
    createDatabase: (Context) -> AppDatabase = ::createAppDatabase,
    createSettingsDataStore: (Context) -> DataStore<Preferences> = { it.settingsDataStore },
    createPageSnapshots: (Context) -> PageSnapshots = {
        FilePageSnapshots(Path(File(it.filesDir, "feed_pages").path))
    },
    createPrefetchScheduler: (Context) -> PrefetchScheduler = ::WorkManagerPrefetchScheduler,
    createNetworkStatus: (Context) -> NetworkStatus = ::AndroidNetworkStatus,
    createFeedApi: (() -> FeedFetcher)? = null,
): AppContainer {
    val appContext = context.applicationContext
    return AppContainer(
        createDatabase = { createDatabase(appContext) },
        createSettingsDataStore = { createSettingsDataStore(appContext) },
        createPageSnapshots = { createPageSnapshots(appContext) },
        createPrefetchScheduler = { createPrefetchScheduler(appContext) },
        createNetworkStatus = { createNetworkStatus(appContext) },
        createHnApi = createHnApi,
        createReaderApi = createReaderApi,
        createPageImageApi = createPageImageApi,
        createFeedApi = createFeedApi,
        versionLabel = versionLabel(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
    )
}
