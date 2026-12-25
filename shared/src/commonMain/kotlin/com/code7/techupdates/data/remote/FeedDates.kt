package com.code7.techupdates.data.remote

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant

/** `Thu, 24 Dec 2026 14:11:52 -0600` (RFC 822 / 1123, also HTTP dates): day, month, year, time, zone. */
private val Rfc822 =
    Regex(
        """(?:[A-Za-z]+,?\s+)?(\d{1,2})[\s-]+([A-Za-z]{3,9})[\s-]+(\d{2,4})""" +
            """\s+(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\s*([+-]\d{2}:?\d{2}|[A-Za-z]{1,5}))?""",
    )

/** `2026-12-25T08:00:00-05:00` (RFC 3339 / W3C): date, then optionally time and zone. */
private val Iso8601 =
    Regex(
        """(\d{4})-(\d{2})-(\d{2})""" +
            """(?:[Tt\s](\d{2}):(\d{2})(?::(\d{2})(?:\.\d+)?)?\s*([Zz]|[+-]\d{2}(?::?\d{2})?)?)?""",
    )

private val Months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

/** Hours from UTC of the zone names feeds use. */
private val ZoneHours =
    "z=0 ut=0 utc=0 gmt=0 bst=1 cet=1 cest=2 est=-5 edt=-4 cst=-6 cdt=-5 mst=-7 mdt=-6 pst=-8 pdt=-7"
        .split(' ')
        .associate { it.substringBefore('=') to it.substringAfter('=').toInt() }

private object Calendar {
    /** Year, month and day lead the groups of both patterns; the zone is last. */
    const val DATE_PARTS = 3
    const val SECONDS_PER_HOUR = 3600
    const val SECONDS_PER_MINUTE = 60
    const val MAX_OFFSET_HOURS = 18
    const val TWO_DIGIT_PIVOT = 50
    const val FIRST_FOUR_DIGIT_YEAR = 1000
    const val YEAR_1900 = 1900
    const val YEAR_2000 = 2000
    const val MONTH_LETTERS = 3
}

/**
 * Epoch seconds of a feed or HTTP date, or null when [text] is not a readable date. A date without a zone is
 * UTC; a zone name this does not know makes the date unreadable.
 */
internal fun parseFeedDate(text: String?): Long? {
    val value = text?.trim().orEmpty()
    val iso = Iso8601.matchEntire(value)
    val rfc = if (iso == null) Rfc822.matchEntire(value) else null
    return when {
        iso != null -> {
            val parts = iso.groupValues.drop(1)
            val date = IntArray(Calendar.DATE_PARTS) { parts[it].toInt() }
            epochSeconds(date, parts.subList(Calendar.DATE_PARTS, parts.lastIndex), parts.last())
        }

        rfc != null -> {
            val parts = rfc.groupValues.drop(1)
            val month = Months.indexOf(parts[1].take(Calendar.MONTH_LETTERS).lowercase()) + 1
            val date = intArrayOf(fullYear(parts[2].toInt()), month, parts[0].toInt())
            epochSeconds(date, parts.subList(Calendar.DATE_PARTS, parts.lastIndex), parts.last())
        }

        else -> {
            null
        }
    }
}

/** RFC 2822: two digits below 50 are 20xx, other two and three digit years count from 1900. */
private fun fullYear(year: Int): Int =
    when {
        year < Calendar.TWO_DIGIT_PIVOT -> year + Calendar.YEAR_2000
        year < Calendar.FIRST_FOUR_DIGIT_YEAR -> year + Calendar.YEAR_1900
        else -> year
    }

private fun epochSeconds(
    date: IntArray,
    time: List<String>,
    zone: String,
): Long? {
    val (hour, minute, second) = time.map { it.toIntOrNull() ?: 0 }
    val offset = offsetSeconds(zone) ?: return null
    // The constructor rejects a month, day or time out of range.
    val local = runCatching { LocalDateTime(date[0], date[1], date[2], hour, minute, second) }.getOrNull()
    return local?.toInstant(UtcOffset.ZERO)?.epochSeconds?.minus(offset)
}

private fun offsetSeconds(zone: String): Int? {
    val sign =
        when (zone.firstOrNull()) {
            '+' -> 1
            '-' -> -1
            else -> 0
        }
    return if (sign == 0) namedOffset(zone) else numericOffset(zone.drop(1).replace(":", ""))?.times(sign)
}

/** No zone at all is UTC. */
private fun namedOffset(zone: String): Int? =
    if (zone.isEmpty()) 0 else ZoneHours[zone.lowercase()]?.times(Calendar.SECONDS_PER_HOUR)

/** `hh` or `hhmm`. */
private fun numericOffset(digits: String): Int? {
    val hours = digits.take(2).toInt()
    val minutes = digits.drop(2).ifEmpty { "0" }.toInt()
    val valid = hours <= Calendar.MAX_OFFSET_HOURS && minutes < Calendar.SECONDS_PER_MINUTE
    return (hours * Calendar.SECONDS_PER_HOUR + minutes * Calendar.SECONDS_PER_MINUTE).takeIf { valid }
}
