package com.code7.techupdates.work

import com.code7.techupdates.AppGraph
import com.code7.techupdates.IosApp
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTask
import platform.BackgroundTasks.BGTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSDate
import platform.Foundation.NSProcessInfo
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.isLowPowerModeEnabled
import platform.SystemConfiguration.SCNetworkReachabilityCreateWithName
import platform.SystemConfiguration.SCNetworkReachabilityFlagsVar
import platform.SystemConfiguration.SCNetworkReachabilityGetFlags
import platform.SystemConfiguration.kSCNetworkReachabilityFlagsIsWWAN
import platform.SystemConfiguration.kSCNetworkReachabilityFlagsReachable

/**
 * The background prefetch job on iOS (Android: WorkManager, see `BackgroundFetch`): a BGAppRefreshTask
 * every [PERIOD_SECONDS] at the earliest; iOS picks the actual time. The Xcode app must list [TASK_ID]
 * under `BGTaskSchedulerPermittedIdentifiers`, enable the `fetch` background mode and call
 * [registerBackgroundFetch] before it finishes launching.
 */
object IosBackgroundFetch {
    const val TASK_ID = "com.code7.techupdates.prefetch"

    /** Same period as Android's `BackgroundFetch.PERIOD_HOURS` (3 h). */
    const val PERIOD_SECONDS = 3 * 60 * 60.0

    /** Asks iOS for the next run, unless one is already pending (keeps its timing, like WorkManager's UPDATE). */
    fun scheduleIfNeeded() {
        BGTaskScheduler.sharedScheduler.getPendingTaskRequestsWithCompletionHandler { requests ->
            val pending = requests.orEmpty().any { (it as? BGTaskRequest)?.identifier == TASK_ID }
            if (!pending) scheduleNext()
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    fun scheduleNext() {
        val request = BGAppRefreshTaskRequest(identifier = TASK_ID)
        request.earliestBeginDate = NSDate.dateWithTimeIntervalSinceNow(PERIOD_SECONDS)
        BGTaskScheduler.sharedScheduler.submitTaskRequest(request, error = null)
    }

    fun cancel() = BGTaskScheduler.sharedScheduler.cancelTaskRequestWithIdentifier(TASK_ID)

    /** One run: the next one is booked first (refresh tasks are one-shot), then the shared prefetcher runs. */
    internal fun run(task: BGTask) {
        IosApp.start()
        val job =
            MainScope().launch {
                val prefs =
                    AppGraph.container.settings.backgroundFetch
                        .first()
                if (prefs.enabled) {
                    scheduleNext()
                    if (mayRun(prefs)) AppGraph.container.articlePrefetcher.run()
                }
                task.setTaskCompletedWithSuccess(true)
            }
        task.expirationHandler = {
            job.cancel()
            task.setTaskCompletedWithSuccess(false)
        }
    }

    /** Android's constraints: not in Low Power Mode, and on Wi-Fi unless "Also on mobile data" is on. */
    private fun mayRun(prefs: BackgroundFetchPrefs): Boolean =
        !NSProcessInfo.processInfo.isLowPowerModeEnabled() && (prefs.onMobileData || !isOnCellular())

    @OptIn(ExperimentalForeignApi::class)
    private fun isOnCellular(): Boolean {
        val reachability = SCNetworkReachabilityCreateWithName(null, "hn.algolia.com") ?: return false
        return memScoped {
            val flags = alloc<SCNetworkReachabilityFlagsVar>()
            SCNetworkReachabilityGetFlags(reachability, flags.ptr) &&
                flags.value and kSCNetworkReachabilityFlagsReachable != 0u &&
                flags.value and kSCNetworkReachabilityFlagsIsWWAN != 0u
        }
    }
}

/** Call from the app delegate's `didFinishLaunching` (BGTaskScheduler requires it before launch ends). */
fun registerBackgroundFetch() {
    BGTaskScheduler.sharedScheduler.registerForTaskWithIdentifier(
        IosBackgroundFetch.TASK_ID,
        usingQueue = null,
    ) { task ->
        task?.let(IosBackgroundFetch::run)
    }
}

/** [PrefetchScheduler] on BGTaskScheduler. */
class BgTaskPrefetchScheduler : PrefetchScheduler {
    override fun apply(prefs: BackgroundFetchPrefs) {
        if (prefs.enabled) IosBackgroundFetch.scheduleIfNeeded() else IosBackgroundFetch.cancel()
    }
}
