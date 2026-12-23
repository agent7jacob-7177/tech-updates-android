package com.code7.techupdates.data

import app.cash.turbine.test
import com.code7.techupdates.data.local.ImagePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private class FakeNetwork(
    initial: Boolean = true,
) : NetworkStatus {
    val state = MutableStateFlow(initial)
    var collectors = 0

    override val unmetered: Flow<Boolean> =
        state
            .onStart { collectors++ }
            .onCompletion { collectors-- }
}

class ImagesAllowedTest {
    @Test
    fun truthTable() =
        runTest {
            for (show in listOf(true, false)) {
                for (wifiOnly in listOf(true, false)) {
                    for (unmetered in listOf(true, false)) {
                        val allowed =
                            imagesAllowedFlow(
                                MutableStateFlow(ImagePrefs(show, wifiOnly)),
                                FakeNetwork(unmetered),
                            ).first()
                        assertEquals(
                            "show=$show wifiOnly=$wifiOnly unmetered=$unmetered",
                            show && (!wifiOnly || unmetered),
                            allowed,
                        )
                    }
                }
            }
        }

    @Test
    fun followsTheNetworkAndSkipsRepeats() =
        runTest {
            val network = FakeNetwork(initial = true)
            imagesAllowedFlow(MutableStateFlow(ImagePrefs()), network).test {
                assertEquals(true, awaitItem())
                network.state.value = false
                assertEquals(false, awaitItem())
                network.state.value = true
                assertEquals(true, awaitItem())
            }
        }

    @Test
    fun followsTheSwitches() =
        runTest {
            val prefs = MutableStateFlow(ImagePrefs())
            val network = FakeNetwork(initial = false)
            imagesAllowedFlow(prefs, network).test {
                assertEquals(false, awaitItem())
                prefs.value = ImagePrefs(show = true, wifiOnly = false)
                assertEquals(true, awaitItem())
                prefs.value = ImagePrefs(show = false, wifiOnly = false)
                assertEquals(false, awaitItem())
                prefs.value = ImagePrefs(show = false, wifiOnly = true)
                expectNoEvents()
            }
        }

    @Test
    fun watchesTheNetworkOnlyWhenWifiOnlyMatters() =
        runTest {
            val prefs = MutableStateFlow(ImagePrefs(show = false, wifiOnly = true))
            val network = FakeNetwork()
            imagesAllowedFlow(prefs, network).test {
                assertEquals(false, awaitItem())
                assertEquals(0, network.collectors)
                prefs.value = ImagePrefs(show = true, wifiOnly = true)
                assertEquals(true, awaitItem())
                assertEquals(1, network.collectors)
                prefs.value = ImagePrefs(show = true, wifiOnly = false)
                expectNoEvents()
                assertEquals(0, network.collectors)
            }
        }
}
