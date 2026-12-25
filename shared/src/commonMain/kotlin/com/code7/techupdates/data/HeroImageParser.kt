package com.code7.techupdates.data

import com.code7.techupdates.domain.safeUrl
import io.ktor.http.URLBuilder
import io.ktor.http.takeFrom

/**
 * Generic pictures many sites of one publisher share (a logo, a default card). A page whose picture is
 * one of these has no picture of its own, so it counts as "none". The one place to extend the list.
 */
object GenericHeroImages {
    private class Rule(
        val hostSuffix: String,
        val path: (String) -> Boolean,
    )

    private val rules =
        listOf(
            Rule("arxiv.org") { it.startsWith("/static/") },
            Rule("bearblog.dev") { it == "/static/og-image.png" },
            Rule("claude.ai") { it == "/images/claude_ogimage.png" },
            Rule("w3.org") { it.endsWith("/w3c-opengraph-image.png") },
        )

    /** True when [imageUrl] (an absolute http(s) URL) is on the list; the query and fragment are ignored. */
    fun isGeneric(imageUrl: String): Boolean {
        val rest = imageUrl.substringAfter("://")
        val host =
            rest
                .substringBefore('/')
                .substringAfterLast('@')
                .substringBefore(':')
                .lowercase()
        val path =
            "/" +
                rest
                    .substringAfter('/', "")
                    .substringBefore('?')
                    .substringBefore('#')
                    .lowercase()
        return rules.any { (host == it.hostSuffix || host.endsWith("." + it.hostSuffix)) && it.path(path) }
    }
}

/** Finds the preview picture in the `<head>` of an article page (task 2106). */
object HeroImageParser {
    private val ogNames = setOf("og:image", "og:image:url", "og:image:secure_url")
    private val twitterNames = setOf("twitter:image", "twitter:image:src")

    private val scheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val entity = Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
    private val named = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'")

    /**
     * The picture URL (absolute, https) of the page at [pageUrl] whose HTML is [html], or null when there is
     * no usable one. `og:image` family values come first, then `twitter:image` ones, each in page order; a
     * value that is not usable (wrong scheme, `[object Object]`, SVG, a generic picture) is skipped.
     */
    fun parse(
        html: String,
        pageUrl: String,
    ): String? {
        val metas = htmlTags(html, setOf("meta")).map(::metaOf).toList()
        return (values(metas, ogNames) + values(metas, twitterNames)).firstNotNullOfOrNull { normalise(it, pageUrl) }
    }

    private class Meta(
        val keys: List<String>,
        val content: String?,
    )

    private fun values(
        metas: List<Meta>,
        names: Set<String>,
    ): Sequence<String> =
        metas
            .asSequence()
            .filter { meta -> meta.keys.any { it in names } }
            .mapNotNull { it.content?.takeIf(String::isNotBlank) }

    private fun metaOf(tag: HtmlTag): Meta =
        Meta(
            keys =
                tag.attributes
                    .filter { it.first == "property" || it.first == "name" }
                    .mapNotNull { it.second?.trim()?.lowercase() },
            content = tag.attributes.firstOrNull { it.first == "content" && it.second != null }?.second,
        )

    private fun normalise(
        rawValue: String,
        pageUrl: String,
    ): String? {
        val value = unescape(rawValue).trim()
        val usable =
            value.none { it.isWhitespace() || it == '[' || it == ']' } &&
                scheme
                    .find(value)
                    ?.value
                    ?.dropLast(1)
                    ?.lowercase()
                    .let { it == null || it == "http" || it == "https" }
        val resolved = if (usable) resolve(value, pageUrl) else null
        val image =
            resolved
                ?.let {
                    safeUrl(it)
                }?.let { if (it.startsWith("http://")) "https" + it.removePrefix("http") else it }
        val isSvg =
            image
                ?.substringBefore('?')
                ?.substringBefore('#')
                ?.lowercase()
                ?.endsWith(".svg") == true
        return image?.takeUnless { isSvg || GenericHeroImages.isGeneric(it) }
    }

    private fun resolve(
        reference: String,
        base: String,
    ): String? =
        try {
            URLBuilder(base)
                .takeFrom(reference)
                .apply { encodedPathSegments = withoutDotSegments(encodedPathSegments) }
                .buildString()
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }

    /** RFC 3986 section 5.2.4 on path segments: drops `.` and applies `..`; a trailing one leaves a trailing slash. */
    private fun withoutDotSegments(segments: List<String>): List<String> {
        val out = ArrayList<String>()
        for ((i, segment) in segments.withIndex()) {
            val last = i == segments.lastIndex
            when {
                segment == "." || segment == ".." -> {
                    if (segment == ".." && out.size > 1) out.removeAt(out.lastIndex)
                    if (last) out += ""
                }

                else -> {
                    out += segment
                }
            }
        }
        return out
    }

    /** Decodes the named (`&amp;` …) and numeric (`&#38;`, `&#x26;`) references of the BMP; others stay as they are. */
    internal fun unescape(text: String): String =
        entity.replace(text) { m ->
            val ref = m.groupValues[1]
            when {
                ref.startsWith(
                    "#x",
                    ignoreCase = true,
                ) -> codePoint(ref.substring("#x".length).toIntOrNull(HEX_RADIX), m.value)

                ref.startsWith("#") -> codePoint(ref.removePrefix("#").toIntOrNull(), m.value)

                else -> named[ref] ?: m.value
            }
        }

    private fun codePoint(
        value: Int?,
        original: String,
    ) = if (value != null && value in 1..MAX_BMP && value !in SURROGATES) value.toChar().toString() else original

    private const val HEX_RADIX = 16
    private const val MAX_BMP = 0xFFFF
    private val SURROGATES = 0xD800..0xDFFF
}
