package com.code7.techupdates

import android.app.Application
import androidx.annotation.VisibleForTesting
import androidx.work.Configuration
import com.code7.techupdates.work.PrefetchWorkerFactory

class TechUpdatesApp :
    Application(),
    Configuration.Provider {
    /** The shared [AppGraph.container]; tests replace it before the UI starts. */
    var container: AppContainer
        get() = AppGraph.container

        @VisibleForTesting internal set(value) {
            AppGraph.container = value
        }

    override fun onCreate() {
        super.onCreate()
        container = androidAppContainer(this)
    }

    /** WorkManager starts on demand with this (its default initializer is removed in the manifest). */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(PrefetchWorkerFactory { container.articlePrefetcher }).build()
}
