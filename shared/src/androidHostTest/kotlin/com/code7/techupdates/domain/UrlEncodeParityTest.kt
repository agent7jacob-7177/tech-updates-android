package com.code7.techupdates.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.URLEncoder

/** [urlEncode] must match `java.net.URLEncoder` byte for byte (it replaced it in `HnApi` and `hnLink`). */
class UrlEncodeParityTest {
    @Test
    fun matchesJavaUrlEncoder() {
        val inputs =
            listOf(
                "",
                "12345",
                "a b",
                "a+b&c=d/e?f#g",
                "~!*'();:@\$,[]",
                ".-_*",
                "Ünïcödé €",
                "日本語",
                "emoji 😀",
                "%41",
                "\t\n\r",
            ) + (0..127).map { it.toChar().toString() }
        inputs.forEach { assertEquals(it, URLEncoder.encode(it, "UTF-8"), urlEncode(it)) }
    }
}
