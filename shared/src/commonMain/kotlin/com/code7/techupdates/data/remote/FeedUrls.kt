package com.code7.techupdates.data.remote

import com.code7.techupdates.AppLinks
import com.code7.techupdates.domain.UriRef
import com.code7.techupdates.domain.domainOf

private val Scheme = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:""")
private const val HTTPS = "https://"

/** [ref] made absolute against [base] (which may be ""), or null when that is not possible. */
internal fun resolveUrl(
    ref: String,
    base: String,
): String? {
    val cleaned = ref.trim().replace(" ", "%20")
    return when {
        cleaned.isEmpty() || cleaned.any { it.isWhitespace() || it.isISOControl() } -> null
        Scheme.containsMatchIn(cleaned) -> cleaned
        else -> runCatching { UriRef.parse(base).resolve(cleaned).toString() }.getOrNull()
    }
}

/** [ref] as an absolute https address with a host, or null; http links are not rewritten. */
internal fun httpsUrl(
    ref: String,
    base: String,
): String? {
    val url = resolveUrl(ref, base)?.takeIf { it.startsWith(HTTPS, ignoreCase = true) } ?: return null
    return (HTTPS + url.substring(HTTPS.length)).takeIf { domainOf(it).isNotEmpty() }
}

/**
 * The seconds a `Retry-After` value (a number of seconds or an HTTP date) asks for, between 0 and
 * [FeedLimits.MAX_RETRY_AFTER_SEC]; null when it is neither.
 */
internal fun retryAfterSeconds(
    value: String,
    nowEpochSec: Long,
): Long? {
    // A number too big for a Long is still a number: the longest wait.
    val seconds =
        if (value.isNotEmpty() && value.all { it in '0'..'9' }) {
            value.toLongOrNull() ?: FeedLimits.MAX_RETRY_AFTER_SEC
        } else {
            value.takeIf { it.length <= FeedLimits.MAX_DATE_CHARS }?.let(::parseFeedDate)?.let { it - nowEpochSec }
        }
    return seconds?.coerceIn(0, FeedLimits.MAX_RETRY_AFTER_SEC)
}

/** `Code7TechUpdates/<version> (+support page)`; [versionLabel] is as in Settings, e.g. "v0.1.0 (1)". */
internal fun feedUserAgent(versionLabel: String): String {
    val version = versionLabel.removePrefix("v").substringBefore(' ')
    val product = if (version.isEmpty()) "Code7TechUpdates" else "Code7TechUpdates/$version"
    return "$product (+${AppLinks.SUPPORT_PAGE})"
}
