package com.code7.techupdates.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.code7.techupdates.data.ArticlePrefetcher
import com.code7.techupdates.data.PrefetchOutcome

/**
 * The periodic background job (#332): one [ArticlePrefetcher] run. An HTTP 429 from the reader ends
 * the run with [Result.retry] (exponential backoff) when [BackgroundFetch.shouldRetry] allows it;
 * every other outcome is a success, so errors never make it loop.
 */
class PrefetchWorker(
    context: Context,
    params: WorkerParameters,
    private val prefetcher: () -> ArticlePrefetcher,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        when (val outcome = prefetcher().run()) {
            is PrefetchOutcome.RateLimited -> {
                if (BackgroundFetch.shouldRetry(outcome.retryAfterMillis, runAttemptCount)) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }

            is PrefetchOutcome.Done, PrefetchOutcome.FeedUnavailable -> {
                Result.success()
            }
        }
}

/** Creates [PrefetchWorker] with the app's [ArticlePrefetcher]; other workers fall back to the default. */
class PrefetchWorkerFactory(
    private val prefetcher: () -> ArticlePrefetcher,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? =
        if (workerClassName == PrefetchWorker::class.java.name) {
            PrefetchWorker(appContext, workerParameters, prefetcher)
        } else {
            null
        }
}
