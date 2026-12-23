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
        val metas = metaTags(html)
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

    /**
     * Every complete meta tag outside comments. Scanned by hand, one pass, because pages are untrusted: a
     * regex here overflowed the stack on malformed tags and took minutes on unclosed comments.
     */
    private fun metaTags(html: String): List<Meta> {
        val metas = mutableListOf<Meta>()
        var i = html.indexOf('<')
        while (i >= 0) {
            var next = i + 1
            if (html.startsWith(COMMENT_START, i)) {
                val end = html.indexOf(COMMENT_END, i + COMMENT_START.length)
                // An unclosed comment hides the rest of the page.
                next = if (end < 0) html.length else end + COMMENT_END.length
            } else if (isMetaTag(html, i)) {
                val tag = AttributeScanner(html, i + META_START.length)
                metas += tag.read()
                next = tag.position
            }
            i = html.indexOf('<', next)
        }
        return metas
    }

    private fun isMetaTag(
        html: String,
        at: Int,
    ): Boolean {
        val after = html.getOrNull(at + META_START.length) ?: return false
        return html.startsWith(META_START, at, ignoreCase = true) && (after.isWhitespace() || after == '/')
    }

    /** Reads the attributes of one tag, from just after its name to its `>` (or the end of the page). */
    private class AttributeScanner(
        private val html: String,
        var position: Int,
    ) {
        fun read(): Meta {
            val keys = mutableListOf<String>()
            var content: String? = null
            skip { it.isWhitespace() || it == '/' }
            while (position < html.length && html[position] != '>') {
                val name = nameAt()
                val value = valueAt()
                when (name) {
                    "property", "name" -> value?.let { keys += it.trim().lowercase() }
                    "content" -> if (content == null) content = value
                }
                skip { it.isWhitespace() || it == '/' }
            }
            return Meta(keys, content)
        }

        private fun nameAt(): String {
            val start = position
            // The first character always belongs to the name, so every attribute moves the scan forward.
            position++
            skip { !it.isWhitespace() && it != '=' && it != '/' && it != '>' }
            return html.substring(start, position).lowercase()
        }

        private fun valueAt(): String? {
            skip { it.isWhitespace() }
            if (html.getOrNull(position) != '=') return null
            position++
            skip { it.isWhitespace() }
            val quote = html.getOrNull(position)?.takeIf { it == '"' || it == '\'' }
            return if (quote == null) bareValue() else quotedValue(quote)
        }

        private fun quotedValue(quote: Char): String {
            val start = ++position
            skip { it != quote }
            return html.substring(start, position).also { if (position < html.length) position++ }
        }

        private fun bareValue(): String {
            val start = position
            skip { !it.isWhitespace() && it != '>' }
            val value = html.substring(start, position)
            // `content=a.png/>`: the slash closes the tag.
            return if (html.getOrNull(position) == '>') value.removeSuffix("/") else value
        }

        private inline fun skip(whileTrue: (Char) -> Boolean) {
            while (position < html.length && whileTrue(html[position])) position++
        }
    }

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

    private const val META_START = "<meta"
    private const val COMMENT_START = "<!--"
    private const val COMMENT_END = "-->"
    private const val HEX_RADIX = 16
    private const val MAX_BMP = 0xFFFF
    private val SURROGATES = 0xD800..0xDFFF
}
