// suppress: TooManyFunctions — domain utilities grouped by concern
package com.code7.techupdates.domain

import kotlin.math.roundToInt

/** Reader rules ported from the web app (`updateReadingTime`, `showReader`, the reader scroll handler). */
@Suppress("TooManyFunctions") // domain utilities grouped by concern
object Reading {
    const val WORDS_PER_MINUTE = 230

    /** JS shows a reading time only above this many words. */
    const val MIN_WORDS_FOR_READING_TIME = 60

    /** JS adds the "only a short preview" note below this many article words. */
    const val SHORT_PREVIEW_WORDS = 80

    private const val MARK_READ_MS_PER_WORD = 60L
    private const val MARK_READ_MIN_MS = 6_000L
    private const val MARK_READ_MAX_MS = 45_000L

    /** JS `textContent.trim().split(/\\s+/).filter(Boolean).length`. */
    fun wordCount(text: String): Int = text.split(Whitespace).count { it.isNotEmpty() }

    /**
     * JS `updateReadingTime`: `max(1, round(words / 230))` minutes, or null for 60 words or fewer.
     * `Math.round` rounds halves up, as here.
     */
    fun readingMinutes(words: Int): Int? =
        if (words > MIN_WORDS_FOR_READING_TIME) maxOf(1, (words.toDouble() / WORDS_PER_MINUTE).roundToInt()) else null

    /**
     * How long the reader must have been open before reaching the end marks the story read (JS
     * `minMs = min(45000, max(6000, words * 60))`, ~20% of normal reading speed).
     */
    fun markReadDelayMillis(words: Int): Long =
        (words * MARK_READ_MS_PER_WORD).coerceIn(MARK_READ_MIN_MS, MARK_READ_MAX_MS)
}

private val Whitespace = Regex("""\s+""")
private val NonAlnum = Regex("""[^a-z0-9]+""")

private fun normalize(s: String) = s.lowercase().replace(NonAlnum, " ").trim()

private val AtxHeading = Regex("""^ {0,3}#{1,2}\s+(.*?)\s*#*\s*$""")
private val SetextUnderline = Regex("""^ {0,3}(=+|-+)\s*$""")
private val EmptyListItem = Regex("""^\s*(?:[-*+]|\d+[.)])\s*$""")

/**
 * Port of JS `tidyArticle`: drops a leading h1/h2 that repeats the headline ([title]) and empty
 * list items / leftovers.
 */
fun tidyMarkdown(
    md: String,
    title: String,
): String {
    val lines = md.lines().toMutableList()
    val first = lines.indexOfFirst { it.isNotBlank() }
    if (first >= 0) {
        val atx = AtxHeading.matchEntire(lines[first])?.groupValues?.get(1)
        val setext =
            lines
                .getOrNull(
                    first + 1,
                )?.takeIf { atx == null && SetextUnderline.matches(it) }
                ?.let { lines[first] }
        val heading = normalize(atx ?: setext.orEmpty())
        if (heading.isNotEmpty() && normalize(title).contains(heading)) {
            repeat(if (atx != null) 1 else 2) { lines.removeAt(first) }
        }
    }
    return lines
        .filterNot { EmptyListItem.matches(it) }
        .joinToString("\n")
        .trim()
}

private val Image = Regex("""!\[([^\]]*)]\(\s*<?([^\)\s>]*)>?(?:\s+"[^"]*")?\s*\)""")

/** What follows a link's label: `](address "title")`. */
private val LinkTarget = Regex("""\]\(\s*<?([^\)\s>]*)>?(?:\s+"[^"]*")?\s*\)""")

/**
 * The index of the `]` that ends a link label starting at [from], or -1. A label may hold one level of
 * `[…]`. Scanned by hand: as a repeated regex group it recurses per character on Kotlin/Native and
 * overflows the stack on a long article.
 */
private fun labelEnd(
    md: String,
    from: Int,
): Int {
    var i = from
    while (i in md.indices && md[i] != ']') {
        // indexOf's -1 leaves the range, which ends the scan.
        i = if (md[i] == '[') md.indexOf(']', i + 1).takeIf { it >= 0 }?.plus(1) ?: -1 else i + 1
    }
    return if (i in md.indices) i else -1
}

/** Replaces each `[label](address)` that is not an image with [replacement]. */
private fun replaceLinks(
    md: String,
    replacement: (label: String, address: String) -> String,
): String =
    buildString {
        var copied = 0
        val lastClose = md.lastIndexOf(']')
        var open = md.indexOf('[')
        while (open in 0 until lastClose) {
            val close = if (md.getOrNull(open - 1) == '!') -1 else labelEnd(md, open + 1)
            val target = if (close < 0) null else LinkTarget.matchAt(md, close)
            if (target != null) {
                appendRange(md, copied, open)
                append(replacement(md.substring(open + 1, close), target.groupValues[1]))
                copied = target.range.last + 1
            }
            open = md.indexOf('[', if (target != null) copied else open + 1)
        }
        appendRange(md, copied, md.length)
    }

/** Resolves [raw] against [baseUrl] and keeps it only if it is http(s) (JS `safeUrl(new URL(raw, base))`). */
fun resolveUrl(
    raw: String,
    baseUrl: String?,
): String? {
    val resolved =
        when {
            raw.isBlank() -> {
                null
            }

            baseUrl == null -> {
                raw
            }

            else -> {
                runCatching {
                    UriRef
                        .parse(baseUrl.replace(" ", "%20"))
                        .resolve(raw.trim().replace(" ", "%20"))
                        .toString()
                }.getOrNull()
            }
        }
    return safeUrl(resolved)
}

/**
 * Port of the link / image half of JS `fillHtml`: images and links get absolute http(s) URLs
 * resolved against [baseUrl]; unsafe or unresolvable images are removed, and unsafe links and
 * in-page anchors (`#…`) are unwrapped to their text.
 */
fun resolveMarkdownUrls(
    md: String,
    baseUrl: String?,
): String {
    val withImages =
        Image.replace(md) { m ->
            val src = resolveUrl(m.groupValues[2], baseUrl) ?: return@replace ""
            "![${m.groupValues[1]}]($src)"
        }
    return replaceLinks(withImages) { text, raw ->
        val href = if (raw.startsWith("#")) null else resolveUrl(raw, baseUrl)
        if (href == null) text else "[$text]($href)"
    }
}

private val MdImage = Regex("""!\[[^\]]*\]\([^)]*\)""")
private val MdLink = Regex("""\[([^\]]*)]\([^)]*\)""")
private val MdSyntax = Regex("""[#*_`>|~]+""")
private val MdRule = Regex("""^\s*[-=]{3,}\s*$""", RegexOption.MULTILINE)

/**
 * Escapes bare `<` characters that could exhaust the JetBrains markdown parser's HTML tag scanner.
 *
 * The parser (org.jetbrains:markdown, via com.mikepenz) SIGSEGVs when it sees `<` followed by
 * thousands of characters without a matching `>`.  This function runs before the parser sees the
 * text; normal articles come out byte-for-byte identical, and only genuinely broken sequences are
 * altered (a bare `<` becomes `&lt;`).
 *
 * The walk is iterative (no recursion), O(n) with a single pass.  It:
 *  - leaves `&lt;` / `&gt;` / `&amp;` etc. untouched
 *  - leaves backtick code spans untouched (the `<` is inside `<code>`)
 *  - leaves valid HTML tags untouched (`<tag>`, `<tag attr="val">`, `<br/>`)
 *  - escapes any other `<` (e.g. `<unclosed` followed by 20 000 characters)
 */
fun parserGuard(md: String): String {
    val out = StringBuilder(md.length)
    var i = 0
    while (i < md.length) {
        val c = md[i]
        when {
            isEntityStart(md, i) -> {
                val end = scanEntity(md, i)
                out.appendRange(md, i, end)
                i = end
            }

            isCodeSpan(md, i) -> {
                val end = scanCodeSpan(md, i)
                out.appendRange(md, i, end)
                i = end
            }

            c == '<' -> {
                if (isHtmlTag(md, i)) {
                    val end = scanHtmlTag(md, i)
                    out.appendRange(md, i, end)
                    i = end
                } else {
                    out.append("&lt;")
                    i++
                }
            }

            else -> {
                out.append(c)
                i++
            }
        }
    }
    return out.toString()
}

/** Returns true if [idx] starts an HTML entity like `&lt;`. */
private fun isEntityStart(
    s: String,
    idx: Int,
): Boolean = s[idx] == '&'

/** Scans an HTML entity from [idx] (inclusive), returns position after it. */
private fun scanEntity(
    s: String,
    idx: Int,
): Int {
    val stop = Regex("""[;&\n]""")
    val match = stop.find(s, idx + 1)
    val end = match?.range?.start ?: s.length
    return if (end < s.length && s[end] == ';') end + 1 else idx + 1
}

/** Returns true if [idx] starts a backtick code span. */
private fun isCodeSpan(
    s: String,
    idx: Int,
): Boolean = s[idx] == '`'

/** Scans a backtick code span from [idx] (inclusive), returns position after it. */
private fun scanCodeSpan(
    s: String,
    idx: Int,
): Int {
    var j = idx + 1
    while (j < s.length && s[j] == '`') j++
    val bkLen = j - idx
    val close = s.indexOf('`', j)
    if (close >= 0 && close + bkLen <= s.length) {
        val inner = s.substring(close + 1, close + bkLen)
        val open = s.substring(idx, j)
        if (inner == open) {
            return close + bkLen + 1
        }
    }
    return idx + 1
}

/** Returns true if [idx] starts a valid HTML tag. */
private fun isHtmlTag(
    s: String,
    idx: Int,
): Boolean {
    val gt = s.indexOf('>', idx + 1)
    if (gt < 0) return false
    val tagContent = s.substring(idx + 1, gt)
    val first = tagContent.firstOrNull()
    return first != null && (
        first in 'a'..'z' ||
            first in 'A'..'Z' ||
            first == '/' ||
            first == '!'
    )
}

/** Scans an HTML tag from [idx] (inclusive), returns position after it. */
private fun scanHtmlTag(
    s: String,
    idx: Int,
): Int {
    val gt = s.indexOf('>', idx + 1)
    return if (gt >= 0) gt + 1 else idx + 1
}

/** Approximate rendered text of [md] (what JS counts with `textContent`): images dropped, links kept as text. */
fun markdownPlainText(md: String): String =
    stripHtml(
        md
            .replace(MdImage, " ")
            .replace(MdLink, "$1")
            .replace(MdRule, " ")
            .replace(MdSyntax, " "),
    )
