package com.code7.techupdates

import android.app.Application
import androidx.annotation.VisibleForTesting
import androidx.work.Configuration
import com.code7.techupdates.work.PrefetchWorkerFactory

class TechUpdatesApp :
    Application(),
    Configuration.Provider {
    lateinit var container: AppContainer
        @VisibleForTesting internal set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** WorkManager starts on demand with this (its default initializer is removed in the manifest). */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(PrefetchWorkerFactory { container.articlePrefetcher }).build()
}
