package com.code7.techupdates.data

import com.code7.techupdates.data.remote.decodeFeedEntities
import com.code7.techupdates.data.remote.hostOf
import com.code7.techupdates.data.remote.httpsUrl
import com.code7.techupdates.data.remote.isPublicHost
import com.code7.techupdates.domain.UriRef
import com.code7.techupdates.domain.cappedName

// The pure rules of "Add a website" (docs/SOURCES_PLAN.md). What the user types and what pages say is
// untrusted: keep it linear.

private const val HTTPS = "https://"

private object Most {
    /** No address is longer; a longer one is not read. */
    const val ADDRESS_CHARS = 2048

    /** More feeds than any page advertises; each one tried is a request. */
    const val ADVERTISED = 5
}

private val FeedTypes = setOf("application/rss+xml", "application/atom+xml", "application/rdf+xml")

/** Where a feed usually is, tried in this order. */
private val CommonPaths =
    listOf("/feed", "/rss", "/feed.xml", "/rss.xml", "/atom.xml", "/index.xml", "/feed.atom")

/**
 * [input] as the https address of a public website, or null. Without a scheme it is read as https; every
 * other scheme (`http`, `file`, `javascript` …), a user name, an IP address and a local name are refused.
 * The host comes out in lower case and the fragment is dropped.
 */
internal fun websiteAddress(input: String): String? {
    val uri = withoutScheme(input.trim())?.let { runCatching { UriRef.parse(HTTPS + it) }.getOrNull() }
    val server = uri?.server?.takeIf { it.userInfo == null && isPublicHost(it.host) }
    return server?.let {
        buildString {
            append(HTTPS).append(it.host.lowercase())
            if (it.port != -1) append(':').append(it.port)
            append(uri.path.orEmpty().ifEmpty { "/" })
            uri.query?.let { query -> append('?').append(query) }
        }
    }
}

/** [text] without `https://` or `//`; null when it is not an address or names another scheme. */
private fun withoutScheme(text: String): String? {
    val plain =
        text.length in 1..Most.ADDRESS_CHARS &&
            text.none { it.isWhitespace() || it.isISOControl() || it == '\\' }
    return when {
        !plain -> null
        text.startsWith(HTTPS, ignoreCase = true) -> text.substring(HTTPS.length)
        else -> text.removePrefix("//").takeIf { !namesScheme(it) }
    }
}

/** Whether [address] starts like `scheme:`; `example.com:8443` does not, its colon is before a port. */
private fun namesScheme(address: String): Boolean {
    val head = address.substringBefore('/').substringBefore('?').substringBefore('#')
    if (':' !in head) return false
    val port = head.substringAfter(':')
    return port.isEmpty() || port.any { it !in '0'..'9' }
}

/** `https://host[:port]` of an https address. */
internal fun originOf(url: String): String =
    HTTPS +
        url
            .substring(HTTPS.length)
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')

/**
 * The feeds the page at [pageUrl] names in `<link rel="alternate">`, as https addresses: at most
 * five, in page order, comment feeds last.
 */
internal fun advertisedFeeds(
    html: String,
    pageUrl: String,
): List<String> {
    var base = pageUrl
    val found = LinkedHashSet<String>()
    htmlTags(html, setOf("base", "link"), skipRawText = true)
        .takeWhile { found.size < Most.ADVERTISED * 2 }
        .forEach { tag ->
            val href = tag["href"]?.takeIf { it.length <= Most.ADDRESS_CHARS }?.let(::decodeFeedEntities)
            when {
                href == null -> Unit
                tag.name == "base" -> base = httpsUrl(href, pageUrl) ?: base
                isFeedLink(tag) -> httpsUrl(href, base)?.takeIf { isPublicHost(hostOf(it)) }?.let(found::add)
            }
        }
    return found.sortedBy { it.contains("comment", ignoreCase = true) }.take(Most.ADVERTISED)
}

private fun isFeedLink(tag: HtmlTag): Boolean =
    tag["rel"]?.lowercase()?.split(' ', '\t', '\n', '\r')?.contains("alternate") == true &&
        tag["type"]?.trim()?.lowercase() in FeedTypes

/** The usual feed addresses of the site [pageUrl] is on. */
internal fun commonFeedAddresses(pageUrl: String): List<String> = CommonPaths.map { originOf(pageUrl) + it }

/**
 * A feed's title as a source name: without control and direction characters, at most 60 characters;
 * [fallback] when nothing is left.
 */
internal fun sourceName(
    title: String,
    fallback: String,
): String {
    val clean = title.filterNot { it.isISOControl() || it.category == CharCategory.FORMAT }.trim()
    return cappedName(clean.ifEmpty { fallback }).trim()
}
