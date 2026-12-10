package com.code7.techupdates.work

import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.local.BackgroundFetchSettings
import kotlinx.coroutines.flow.distinctUntilChanged

/** Schedules or cancels the background job (a seam for fakes in tests). */
fun interface PrefetchScheduler {
    fun apply(prefs: BackgroundFetchPrefs)
}

/** Keeps the job in line with the settings: applies them now and after every change. */
suspend fun syncBackgroundFetch(
    settings: BackgroundFetchSettings,
    scheduler: PrefetchScheduler,
) {
    settings.backgroundFetch.distinctUntilChanged().collect(scheduler::apply)
}
