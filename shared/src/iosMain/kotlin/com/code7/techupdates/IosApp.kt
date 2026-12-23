package com.code7.techupdates

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.window.ComposeUIViewController
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.code7.techupdates.data.FilePageSnapshots
import com.code7.techupdates.data.IosNetworkStatus
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.createAppDatabase
import com.code7.techupdates.domain.DeepLink
import com.code7.techupdates.ui.App
import com.code7.techupdates.ui.Routes
import com.code7.techupdates.uikit.MainViewController
import com.code7.techupdates.work.BgTaskPrefetchScheduler
import com.code7.techupdates.work.syncBackgroundFetch
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.io.files.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSUserDomainMask

/** The iOS app's root view controller: the shared [App] (the Xcode project hosts it). */
fun MainViewController(): MainViewController {
    IosApp.start()
    val arguments = NSProcessInfo.processInfo.arguments.filterIsInstance<String>()
    val startRoute = screenRoute(arguments)
    val slowMessages = hasSlowMessages(arguments)
    return ComposeUIViewController {
        val storyId by IosApp.pendingStoryId.collectAsStateWithLifecycle()
        val accessibility = if (slowMessages) SlowMessages else LocalAccessibilityManager.current
        CompositionLocalProvider(LocalAccessibilityManager provides accessibility) {
            App(
                deepLinkStoryId = storyId,
                onDeepLinkHandled = { IosApp.pendingStoryId.value = null },
                startRoute = startRoute,
            )
        }
    }
}

private val TopLevelScreens = setOf(Routes.NEWS, Routes.FOR_YOU, Routes.LIBRARY, Routes.SETTINGS)
private val DetailScreen = Regex("(story|comments)/[0-9]+")

/**
 * The screen named by a `-screen <route>` launch argument (`xcrun simctl launch … -screen settings`):
 * a top-level route, `story/<id>` or `comments/<id>`; null when absent or unknown.
 */
internal fun screenRoute(arguments: List<String>): String? {
    val flag = arguments.indexOf("-screen")
    if (flag < 0) return null
    return arguments.getOrNull(flag + 1)?.takeIf { it in TopLevelScreens || DetailScreen.matches(it) }
}

/**
 * True with a `-slowMessages true` launch argument, for the regression flows only: reading the screen takes the
 * test tool about 10 s on iOS, longer than the 4 s an Undo message stays up.
 */
internal fun hasSlowMessages(arguments: List<String>): Boolean {
    val flag = arguments.indexOf("-slowMessages")
    return flag >= 0 && arguments.getOrNull(flag + 1) == "true"
}

/** Keeps messages up for a minute; Material asks this for how long to show each one. */
private object SlowMessages : AccessibilityManager {
    private const val MESSAGE_MS = 60_000L

    override fun calculateRecommendedTimeoutMillis(
        originalTimeoutMillis: Long,
        containsIcons: Boolean,
        containsText: Boolean,
        containsControls: Boolean,
    ): Long = maxOf(originalTimeoutMillis, MESSAGE_MS)
}

/** App-wide iOS state: the [AppContainer], deep links and the background job's schedule. */
object IosApp {
    /** Story id from a web reader link, waiting to be opened by the app's navigation. */
    val pendingStoryId = MutableStateFlow<String?>(null)

    private var started = false

    /** Creates the [AppContainer] once (also from a background launch) and keeps the background job in step. */
    fun start() {
        if (started) return
        started = true
        val container = iosAppContainer()
        AppGraph.container = container
        MainScope().launch(Dispatchers.Default) {
            syncBackgroundFetch(container.settings, container.prefetchScheduler)
        }
    }

    /** For `onOpenURL`: opens the story of a web reader link; false when [url] is not one. */
    fun openUrl(url: String): Boolean {
        val id = DeepLink.storyId(url) ?: return false
        pendingStoryId.value = id
        return true
    }
}

/**
 * The iOS [AppContainer]: the database, settings and saved feed pages under Application Support
 * (same file names as on Android), BGTaskScheduler for the background job.
 */
fun iosAppContainer(): AppContainer {
    val dir = applicationSupportDirectory()
    return AppContainer(
        createDatabase = { createAppDatabase("$dir/${AppDatabase.NAME}") },
        createSettingsDataStore = {
            PreferenceDataStoreFactory.createWithPath(produceFile = { "$dir/settings.preferences_pb".toPath() })
        },
        createPageSnapshots = { FilePageSnapshots(Path(dir, "feed_pages")) },
        createPrefetchScheduler = { BgTaskPrefetchScheduler() },
        createNetworkStatus = { IosNetworkStatus() },
        versionLabel = bundleVersionLabel(),
    )
}

@OptIn(ExperimentalForeignApi::class)
private fun applicationSupportDirectory(): String {
    val url =
        NSFileManager.defaultManager.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
    return requireNotNull(url?.path) { "No Application Support directory" }
}

/** "v<CFBundleShortVersionString> (<CFBundleVersion>)", like Android's version name and code. */
private fun bundleVersionLabel(): String {
    val info = NSBundle.mainBundle.infoDictionary.orEmpty()
    val name = info["CFBundleShortVersionString"] as? String
    val code = (info["CFBundleVersion"] as? String)?.toIntOrNull()
    return if (name != null && code != null) versionLabel(name, code) else ""
}
