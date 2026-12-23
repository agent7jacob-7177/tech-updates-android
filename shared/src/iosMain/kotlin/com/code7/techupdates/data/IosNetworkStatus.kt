package com.code7.techupdates.data

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import platform.Network.nw_path_get_status
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_is_expensive
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_queue_create

/**
 * [NetworkStatus] from NWPathMonitor: unmetered means the path is satisfied, not expensive (cellular,
 * personal hotspot) and not constrained (Low Data Mode). The monitor runs only while the flow is collected.
 */
class IosNetworkStatus : NetworkStatus {
    @OptIn(ExperimentalForeignApi::class)
    override val unmetered: Flow<Boolean> =
        callbackFlow {
            val monitor = nw_path_monitor_create()
            nw_path_monitor_set_update_handler(monitor) { path ->
                trySend(
                    nw_path_get_status(path) == nw_path_status_satisfied &&
                        !nw_path_is_expensive(path) &&
                        !nw_path_is_constrained(path),
                )
            }
            nw_path_monitor_set_queue(monitor, dispatch_queue_create("network-status", null))
            nw_path_monitor_start(monitor)
            awaitClose { nw_path_monitor_cancel(monitor) }
        }.distinctUntilChanged()
}
