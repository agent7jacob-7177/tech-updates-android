package com.code7.techupdates.data.remote

import io.ktor.client.engine.HttpClientEngine

/** The platform's HTTP engine: OkHttp on Android, NSURLSession (Darwin) on iOS. */
expect fun defaultHttpEngine(): HttpClientEngine

/**
 * An engine without an HTTP cache of its own, for feeds: the app sends the validators itself and must see the
 * server's 304, and nothing may be answered without asking the server.
 */
expect fun uncachedHttpEngine(): HttpClientEngine
