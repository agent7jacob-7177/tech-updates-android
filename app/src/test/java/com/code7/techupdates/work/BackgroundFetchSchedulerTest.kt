package com.code7.techupdates.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.ui.settings.FakeBackgroundFetch
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class BackgroundFetchSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: WorkManagerPrefetchScheduler

    @Before
    fun setUp() {
        val config = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)
        scheduler = WorkManagerPrefetchScheduler { workManager }
    }

    @After
    fun tearDown() {
        WorkManagerTestInitHelper.closeWorkDatabase()
    }

    private fun works(): List<WorkInfo> = workManager.getWorkInfosForUniqueWork(BackgroundFetch.WORK_NAME).get()

    private fun work(): WorkInfo = works().single()

    @Test
    fun enabled_schedulesAPeriodicJob_onUnmeteredNetworkWithBatteryNotLow() {
        scheduler.apply(BackgroundFetchPrefs(enabled = true, onMobileData = false))

        val info = work()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(NetworkType.UNMETERED, info.constraints.requiredNetworkType)
        assertTrue(info.constraints.requiresBatteryNotLow())
        assertEquals(TimeUnit.HOURS.toMillis(BackgroundFetch.PERIOD_HOURS), info.periodicityInfo?.repeatIntervalMillis)
    }

    @Test
    fun mobileData_allowsAnyConnectedNetwork() {
        scheduler.apply(BackgroundFetchPrefs(enabled = true, onMobileData = true))

        val info = work()
        assertEquals(NetworkType.CONNECTED, info.constraints.requiredNetworkType)
        assertTrue(info.constraints.requiresBatteryNotLow())
    }

    @Test
    fun changingTheSettings_updatesTheSameJob() {
        scheduler.apply(BackgroundFetchPrefs(enabled = true, onMobileData = false))
        val id = work().id
        scheduler.apply(BackgroundFetchPrefs(enabled = true, onMobileData = false))
        scheduler.apply(BackgroundFetchPrefs(enabled = true, onMobileData = true))

        assertEquals(id, work().id)
        assertEquals(NetworkType.CONNECTED, work().constraints.requiredNetworkType)
    }

    @Test
    fun disabled_cancelsTheJob_andEnablingSchedulesItAgain() {
        scheduler.apply(BackgroundFetchPrefs(enabled = true))
        scheduler.apply(BackgroundFetchPrefs(enabled = false))
        assertEquals(WorkInfo.State.CANCELLED, work().state)

        scheduler.apply(BackgroundFetchPrefs(enabled = true))
        assertTrue(works().any { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun disabledFromTheStart_schedulesNothing() {
        scheduler.apply(BackgroundFetchPrefs(enabled = false))
        assertFalse(works().any { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun sync_appliesTheSettingsNowAndOnEveryChange() =
        runTest {
            val settings = FakeBackgroundFetch()
            val applied = mutableListOf<BackgroundFetchPrefs>()
            val job = launch { syncBackgroundFetch(settings, applied::add) }
            runCurrent()
            settings.setDownloadOnMobileData(true)
            runCurrent()
            settings.setBackgroundDownload(false)
            runCurrent()
            job.cancel()

            assertEquals(
                listOf(
                    BackgroundFetchPrefs(enabled = true, onMobileData = false),
                    BackgroundFetchPrefs(enabled = true, onMobileData = true),
                    BackgroundFetchPrefs(enabled = false, onMobileData = true),
                ),
                applied,
            )
        }
}
