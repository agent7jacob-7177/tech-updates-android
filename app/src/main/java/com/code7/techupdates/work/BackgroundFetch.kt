package com.code7.techupdates.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.local.BackgroundFetchSettings
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.concurrent.TimeUnit

/** Schedule of the background prefetch job, in one place. */
object BackgroundFetch {
    /** Unique periodic work name. */
    const val WORK_NAME = "article-prefetch"

    /** How often the job runs (WorkManager may run it later, e.g. in Doze). */
    const val PERIOD_HOURS = 3L

    /** First retry after an HTTP 429; doubles with each further retry (WorkManager caps it at 5 h). */
    const val BACKOFF_MINUTES = 15L

    /** After this many retries in a row the job waits for its next regular run instead. */
    const val MAX_RETRIES = 3

    /** Unmetered network (Wi-Fi) unless [BackgroundFetchPrefs.onMobileData]; never on low battery. */
    fun constraints(prefs: BackgroundFetchPrefs): Constraints =
        Constraints
            .Builder()
            .setRequiredNetworkType(if (prefs.onMobileData) NetworkType.CONNECTED else NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .build()

    fun request(prefs: BackgroundFetchPrefs): PeriodicWorkRequest =
        PeriodicWorkRequestBuilder<PrefetchWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(constraints(prefs))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()

    /** WorkManager's delay before retry number `runAttemptCount + 1` (exponential from [BACKOFF_MINUTES]). */
    fun backoffMillis(runAttemptCount: Int): Long = TimeUnit.MINUTES.toMillis(BACKOFF_MINUTES) shl runAttemptCount

    /**
     * After an HTTP 429: retry (with backoff) when WorkManager's next backoff delay is at least the
     * server's `Retry-After` and fewer than [MAX_RETRIES] retries were made; otherwise wait for the next
     * regular run, [PERIOD_HOURS] later. Never retries straight away.
     */
    fun shouldRetry(
        retryAfterMillis: Long?,
        runAttemptCount: Int,
    ): Boolean = runAttemptCount < MAX_RETRIES && (retryAfterMillis ?: 0L) <= backoffMillis(runAttemptCount)
}

/** Schedules or cancels the background job (a seam for fakes in tests). */
fun interface PrefetchScheduler {
    fun apply(prefs: BackgroundFetchPrefs)
}

/**
 * [PrefetchScheduler] on WorkManager: one unique periodic job. `UPDATE` keeps its timing when the
 * same settings are applied again (every app start) and swaps the constraints when they change.
 */
class WorkManagerPrefetchScheduler(
    private val workManager: () -> WorkManager,
) : PrefetchScheduler {
    constructor(context: Context) : this({ WorkManager.getInstance(context) })

    override fun apply(prefs: BackgroundFetchPrefs) {
        if (prefs.enabled) {
            workManager().enqueueUniquePeriodicWork(
                BackgroundFetch.WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                BackgroundFetch.request(prefs),
            )
        } else {
            workManager().cancelUniqueWork(BackgroundFetch.WORK_NAME)
        }
    }
}

/** Keeps the job in line with the settings: applies them now and after every change. */
suspend fun syncBackgroundFetch(
    settings: BackgroundFetchSettings,
    scheduler: PrefetchScheduler,
) {
    settings.backgroundFetch.distinctUntilChanged().collect(scheduler::apply)
}
