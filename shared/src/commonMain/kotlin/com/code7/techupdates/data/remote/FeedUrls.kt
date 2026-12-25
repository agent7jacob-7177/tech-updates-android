package com.code7.techupdates.data.remote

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
