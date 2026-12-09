package com.code7.techupdates.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [ReaderApi.parseRetryAfter] moved from java.time (`DateTimeFormatter.RFC_1123_DATE_TIME`) to
 * kotlinx-datetime (`DateTimeComponents.Formats.RFC_1123`). The expected values were recorded by
 * running the old java.time implementation with [NOW].
 */
class ReaderDateParityTest {
    private fun parse(value: String) = ReaderApi.parseRetryAfter(value, NOW)

    @Test
    fun rfc1123Date() {
        assertEquals(96_205_600_000L, parse("Wed, 02 Dec 2026 10:00:00 GMT"))
    }

    /** The old parser only understood RFC 1123, so ISO-8601 dates were already rejected. */
    @Test
    fun iso8601WithOffset() {
        assertEquals(null, parse("2026-12-02T10:00:00+01:00"))
    }

    @Test
    fun iso8601WithZ() {
        assertEquals(null, parse("2026-12-02T10:00:00Z"))
    }

    @Test
    fun garbage() {
        assertEquals(null, parse("garbage"))
    }

    @Test
    fun empty() {
        assertEquals(null, parse(""))
        assertEquals(null, parse("   "))
    }

    @Test
    fun rfc1123Variants_matchOldParser() {
        val recorded =
            mapOf(
                "02 Dec 2026 10:00:00 GMT" to 96_205_600_000L,
                "Wed, 2 Dec 2026 10:00:00 GMT" to 96_205_600_000L,
                "Wed, 02 Dec 2026 10:00 GMT" to 96_205_600_000L,
                "Wed, 02 Dec 2026 10:00:00 +0100" to 96_202_000_000L,
                "Wed, 02 Dec 2026 10:00:00 -0530" to 96_225_400_000L,
                "Wed, 02 Dec 2026 10:00:00 +0000" to 96_205_600_000L,
                "Sat, 28 Feb 2026 10:00:00 GMT" to 72_272_800_000L,
                "Thu, 02 Dec 2026 10:00:00 GMT" to null,
                "Mon, 30 Feb 2026 10:00:00 GMT" to null,
                "Wed, 02 Dec 2026 10:00:60 GMT" to null,
                "Wed, 02 Dec 2026 10:00:00 GMT extra" to null,
                "Wednesday, 02 Dec 2026 10:00:00 GMT" to null,
                "Wed,02 Dec 2026 10:00:00 GMT" to null,
                "Wed, 02 Dec 2026 10:00:00 +01:00" to null,
            )
        recorded.forEach { (value, expected) -> assertEquals(value, expected, parse(value)) }
    }

    /**
     * Known differences on non-standard input (old java.time result in the comment). RFC 9110
     * HTTP-dates are case-sensitive, use "GMT", four-digit years and hours 00-23, so real
     * `Retry-After` headers are unaffected.
     */
    @Test
    fun nonStandardInput_knownDifferences() {
        assertEquals(96_205_600_000L, parse("Wed, 02 Dec 2026 10:00:00 UT")) // old: null
        assertEquals(96_205_600_000L, parse("Wed, 02 Dec 2026 10:00:00 Z")) // old: null
        assertEquals(null, parse("Wed, 02 Dec 2026 10:00:00 gmt")) // old: 96205600000
        assertEquals(null, parse("wed, 02 dec 2026 10:00:00 GMT")) // old: 96205600000
        assertEquals(null, parse("Wed, 02 Dec 2026 24:00:00 GMT")) // old: 96256000000
        assertEquals(null, parse("Wed, 02 Dec 26 10:00:00 GMT")) // old: 0
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
