package com.code7.techupdates.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.engine.darwin.DarwinClientEngineConfig
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSessionConfiguration

actual fun defaultHttpEngine(): HttpClientEngine = Darwin.create()

actual fun uncachedHttpEngine(): HttpClientEngine = uncachedDarwinEngine()

/** [also] is a test seam: it lets a test point the engine at its own server, and runs after the settings above it. */
internal fun uncachedDarwinEngine(also: DarwinClientEngineConfig.() -> Unit = {}): HttpClientEngine =
    Darwin.create {
        configureSession { withoutCache() }
        // A request's own policy counts over the session's.
        configureRequest { setCachePolicy(NSURLRequestReloadIgnoringLocalCacheData) }
        also()
    }

/** NSURLSession's shared cache would answer for the server, and turn its 304 into the cached 200. */
internal fun NSURLSessionConfiguration.withoutCache() {
    URLCache = null
    requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData
}
