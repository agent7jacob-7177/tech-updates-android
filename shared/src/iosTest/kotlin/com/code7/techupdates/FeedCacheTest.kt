package com.code7.techupdates

import com.code7.techupdates.data.remote.withoutCache
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSessionConfiguration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FeedCacheTest {
    @Test
    fun feedSessionsHaveNoCache() {
        val configuration = NSURLSessionConfiguration.defaultSessionConfiguration()
        assertNotNull(configuration.URLCache)

        configuration.withoutCache()

        assertNull(configuration.URLCache)
        assertEquals(NSURLRequestReloadIgnoringLocalCacheData, configuration.requestCachePolicy)
    }
}
