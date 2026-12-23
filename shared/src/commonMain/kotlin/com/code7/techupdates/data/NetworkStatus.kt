package com.code7.techupdates.data

import com.code7.techupdates.data.local.ImagePrefs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** Whether the device is on an unmetered connection (Wi-Fi, ethernet). Platform code implements it. */
interface NetworkStatus {
    /**
     * True while the current network is connected and not metered. The platform listener runs only
     * while someone collects this flow.
     */
    val unmetered: Flow<Boolean>
}

/**
 * Show images && (!wifiOnly || unmetered). [network] is only watched while both switches need it, so
 * no listener is registered when pictures are off or allowed everywhere.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun imagesAllowedFlow(
    images: Flow<ImagePrefs>,
    network: NetworkStatus,
): Flow<Boolean> =
    images
        .flatMapLatest { prefs ->
            when {
                !prefs.show -> flowOf(false)
                !prefs.wifiOnly -> flowOf(true)
                else -> network.unmetered
            }
        }.distinctUntilChanged()
