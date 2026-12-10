package com.code7.techupdates.data.remote

import io.ktor.client.engine.HttpClientEngine

/** The platform's HTTP engine: OkHttp on Android, NSURLSession (Darwin) on iOS. */
expect fun defaultHttpEngine(): HttpClientEngine
