package com.code7.techupdates.data

import kotlin.time.Clock

/** Wall-clock time in epoch milliseconds (`currentTimeMillis()` on every platform). */
fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
