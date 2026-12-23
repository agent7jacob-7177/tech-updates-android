package com.code7.techupdates

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.TIRAMISU])
class AndroidNetworkStatusTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val network = Shadow.newInstanceOf(Network::class.java)

    private fun callbacks() = shadowOf(manager).networkCallbacks

    private fun capabilities(notMetered: Boolean): NetworkCapabilities {
        val caps = ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (notMetered) shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return caps
    }

    @Test
    fun reportsTheDefaultNetworksMeteredState() =
        runTest {
            AndroidNetworkStatus(context).unmetered.test {
                assertEquals(false, awaitItem())
                val callback = callbacks().single()
                callback.onCapabilitiesChanged(network, capabilities(notMetered = true))
                assertEquals(true, awaitItem())
                callback.onCapabilitiesChanged(network, capabilities(notMetered = false))
                assertEquals(false, awaitItem())
                callback.onCapabilitiesChanged(network, capabilities(notMetered = true))
                assertEquals(true, awaitItem())
                callback.onLost(network)
                assertEquals(false, awaitItem())
            }
        }

    @Test
    fun repeatedStatesAreSkipped() =
        runTest {
            AndroidNetworkStatus(context).unmetered.test {
                assertEquals(false, awaitItem())
                val callback = callbacks().single()
                callback.onCapabilitiesChanged(network, capabilities(notMetered = false))
                callback.onLost(network)
                callback.onCapabilitiesChanged(network, capabilities(notMetered = true))
                assertEquals(true, awaitItem())
            }
        }

    @Test
    fun registersOnlyWhileCollected() =
        runTest {
            val status = AndroidNetworkStatus(context)
            assertEquals(0, callbacks().size)
            status.unmetered.test {
                awaitItem()
                assertEquals(1, callbacks().size)
            }
            assertEquals(0, callbacks().size)
        }
}
