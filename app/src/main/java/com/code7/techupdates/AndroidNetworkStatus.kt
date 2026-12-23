package com.code7.techupdates

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.code7.techupdates.data.NetworkStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * [NetworkStatus] from the default network's capabilities: unmetered means `NET_CAPABILITY_NOT_METERED`.
 * The callback is registered when the flow is collected and unregistered when collection ends.
 */
class AndroidNetworkStatus(
    context: Context,
) : NetworkStatus {
    private val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override val unmetered: Flow<Boolean> =
        callbackFlow {
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities,
                    ) {
                        trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
                    }

                    override fun onLost(network: Network) {
                        trySend(false)
                    }

                    override fun onUnavailable() {
                        trySend(false)
                    }
                }
            // No default network: the callback stays quiet, so start from "not unmetered".
            trySend(false)
            manager.registerDefaultNetworkCallback(callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.distinctUntilChanged()
}
