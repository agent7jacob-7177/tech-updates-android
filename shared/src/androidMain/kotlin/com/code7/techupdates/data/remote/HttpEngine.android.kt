package com.code7.techupdates.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

actual fun defaultHttpEngine(): HttpClientEngine = OkHttp.create()

/** OkHttp caches only when it is given a cache, and it is not. */
actual fun uncachedHttpEngine(): HttpClientEngine = OkHttp.create()
