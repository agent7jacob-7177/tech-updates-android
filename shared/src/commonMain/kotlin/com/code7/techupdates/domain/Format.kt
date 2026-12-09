package com.code7.techupdates.domain

private object DefaultPort {
    const val HTTP = 80
    const val HTTPS = 443
}

private class ParsedUrl(
    val scheme: String,
    val host: String,
    val uri: UriRef,
)

/** Lenient absolute-URL parse approximating the WHATWG `new URL(url)` used by the web app. */
private fun parseUrl(url: String?): ParsedUrl? {
    val trimmed = url?.trim().orEmpty()
    val uri = if (trimmed.isEmpty()) null else runCatching { UriRef.parse(trimmed.replace(" ", "%20")) }.getOrNull()
    val scheme = uri?.scheme?.lowercase() ?: return null
    val host =
        uri.server?.host ?: uri.authority
            ?.raw
            ?.substringAfterLast('@')
            ?.substringBefore(':')
    return ParsedUrl(scheme, host.orEmpty().lowercase(), uri)
}

/** Port of JS `domainOf(url)`: hostname without a leading `www.`, or "" when unparseable. */
fun domainOf(url: String?): String = parseUrl(url)?.host?.removePrefix("www.").orEmpty()

/**
 * Port of JS `safeUrl(url)`: the normalised URL when its scheme is http/https, else null
 * (blocks `javascript:`, `data:` etc.).
 */
fun safeUrl(url: String?): String? {
    val p = parseUrl(url)?.takeIf { (it.scheme == "http" || it.scheme == "https") && it.host.isNotEmpty() }
    return p?.let {
        val defaultPort = if (it.scheme == "http") DefaultPort.HTTP else DefaultPort.HTTPS
        val port = it.uri.server?.port ?: -1
        buildString {
            append(it.scheme).append("://")
            it.uri.server
                ?.userInfo
                ?.let { info -> append(info).append('@') }
            append(it.host)
            if (port != -1 && port != defaultPort) append(':').append(port)
            append(it.uri.path?.ifEmpty { "/" } ?: "/")
            it.uri.query?.let { q -> append('?').append(q) }
            it.uri.fragment?.let { f -> append('#').append(f) }
        }
    }
}

/** A server-based authority: `[userInfo@]host[:port]`, [port] -1 when absent. */
internal class UriServer(
    val userInfo: String?,
    val host: String,
    val port: Int,
)

/** The raw authority, and its [server] form, null when it is only a registry name (`URI.getHost()` is null). */
internal class UriAuthority(
    val raw: String,
    val server: UriServer?,
)

/**
 * A URI reference with the semantics of the JDK `URI` class (RFC 2396 + RFC 2732), in plain Kotlin so
 * the domain package also builds for iOS. Components are raw (still percent-encoded). [path] is null
 * only for an opaque URI (`mailto:…`), whose scheme-specific part is [opaquePart]. [server] is null
 * when the authority is missing or only registry-based (e.g. `my_host.dev`, `exa%20mple.com`).
 */
internal class UriRef(
    val scheme: String?,
    val opaquePart: String?,
    val authority: UriAuthority?,
    val path: String?,
    val query: String?,
    val fragment: String?,
) {
    val server: UriServer? get() = authority?.server

    /** `URI.resolve(String)`: RFC 2396 section 5.2, throwing [IllegalArgumentException] for a malformed [ref]. */
    fun resolve(ref: String): UriRef = resolve(parse(ref))

    private fun resolve(child: UriRef): UriRef {
        val basePath = path
        val childPath = child.path
        return when {
            basePath == null || childPath == null || child.scheme != null -> {
                child
            }

            child.authority != null -> {
                UriRef(scheme, null, child.authority, childPath, child.query, child.fragment)
            }

            childPath.isEmpty() && child.fragment != null && child.query == null -> {
                UriRef(scheme, null, authority, basePath, query, child.fragment)
            }

            else -> {
                val resolved = if (childPath.startsWith('/')) childPath else resolvePath(basePath, childPath)
                UriRef(scheme, null, authority, resolved, child.query, child.fragment)
            }
        }
    }

    /** RFC 2396 5.2 (6): merge with the base path, then drop `.` and `segment/..` segments. */
    private fun resolvePath(
        base: String,
        child: String,
    ): String {
        val i = base.lastIndexOf('/')
        val merged =
            when {
                child.isEmpty() -> base.substring(0, i + 1)
                i >= 0 || scheme == null -> base.substring(0, i + 1) + child
                else -> "/$child"
            }
        return normalizePath(merged)
    }

    override fun toString(): String =
        buildString {
            scheme?.let { append(it).append(':') }
            if (path == null) {
                append(opaquePart)
            } else {
                authority?.let { append("//").append(it.raw) }
                append(path)
                query?.let { append('?').append(it) }
            }
            fragment?.let { append('#').append(it) }
        }

    companion object {
        /** Parses like `URI(input)`, throwing [IllegalArgumentException] where that throws. */
        fun parse(input: String): UriRef =
            UriParser.parse(input) ?: throw IllegalArgumentException("Malformed URI: $input")
    }
}

/**
 * The JDK `URI.normalize` on a path: removes `.` segments and `x/..` pairs (a leading `..` stays)
 * and collapses repeated slashes.
 */
private fun normalizePath(path: String): String {
    // Each kept segment, and whether a slash followed it.
    val kept = ArrayDeque<Pair<String, Boolean>>()
    val segments = path.split('/')
    segments.forEachIndexed { index, segment ->
        when {
            segment.isEmpty() || segment == "." -> Unit
            segment == ".." && kept.isNotEmpty() && kept.last().first != ".." -> kept.removeLast()
            else -> kept.addLast(segment to (index < segments.lastIndex))
        }
    }
    return buildString {
        if (path.startsWith('/')) append('/')
        kept.forEach { (segment, slashAfter) -> append(segment).append(if (slashAfter) "/" else "") }
    }
}

/** Character classes of RFC 2396 as the JDK `URI` class uses them. */
private object UriChars {
    private const val ALPHA = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    const val DIGIT = "0123456789"
    const val ALPHANUM = ALPHA + DIGIT
    const val HEX = DIGIT + "abcdefABCDEF"
    const val SCHEME = "$ALPHANUM+-."
    const val SCOPE_ID = "${ALPHANUM}_."
    private const val UNRESERVED = "$ALPHANUM-_.!~*'()"
    const val URIC = "$UNRESERVED;/?:@&=+$,[]"
    const val PATH = "$UNRESERVED:@&=+$,;/"
    const val USER_INFO = "$UNRESERVED;:&=+$,"
    const val REG_NAME = "$UNRESERVED$,;:@&=+"
    private const val ESCAPE_LENGTH = 3
    private const val FIRST_NON_ASCII = 128
    private const val SCANNING = -2
    private val Separators =
        setOf(CharCategory.SPACE_SEPARATOR, CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR)

    fun isLetter(c: Char) = c in 'a'..'z' || c in 'A'..'Z'

    /**
     * Index after the run of [s] made of [allowed] chars, `%XX` escapes and visible non-ASCII chars;
     * -1 if the run reaches a malformed escape.
     */
    fun scanEscaped(
        s: String,
        allowed: String,
    ): Int {
        var p = 0
        var end = SCANNING
        while (end == SCANNING) {
            val c = s.getOrNull(p)
            when {
                c == null -> end = p
                c in allowed -> p++
                c == '%' -> if (isEscape(s, p)) p += ESCAPE_LENGTH else end = -1
                c.code > FIRST_NON_ASCII && c.category !in Separators && !c.isISOControl() -> p++
                else -> end = p
            }
        }
        return end
    }

    private fun isEscape(
        s: String,
        p: Int,
    ) = p + ESCAPE_LENGTH <= s.length && s[p + 1] in HEX && s[p + 2] in HEX

    fun isValid(
        s: String?,
        allowed: String,
    ) = s == null || scanEscaped(s, allowed) == s.length
}

/** The parser behind [UriRef.parse]: null where the JDK `URI` constructor throws. */
private object UriParser {
    fun parse(input: String): UriRef? {
        val colon = input.indexOfFirst { it == ':' || it == '/' || it == '?' || it == '#' }
        if (colon < 0 || input[colon] != ':') return hierarchical(null, input)
        val scheme = input.substring(0, colon)
        val rest = input.substring(colon + 1)
        val validScheme = scheme.isNotEmpty() && UriChars.isLetter(scheme[0]) && scheme.all { it in UriChars.SCHEME }
        return when {
            !validScheme || rest.isEmpty() -> null
            rest[0] == '/' -> hierarchical(scheme, rest)
            else -> opaque(scheme, rest)
        }
    }

    private fun opaque(
        scheme: String,
        rest: String,
    ): UriRef? {
        val part = rest.substringBefore('#')
        val fragment = if ('#' in rest) rest.substringAfter('#') else null
        val valid =
            part.isNotEmpty() && UriChars.isValid(part, UriChars.URIC) && UriChars.isValid(fragment, UriChars.URIC)
        return if (valid) UriRef(scheme, part, null, null, null, fragment) else null
    }

    private fun hierarchical(
        scheme: String?,
        s: String,
    ): UriRef? {
        // "//" may be followed by an empty authority only when a path, query or fragment comes next.
        val authorityEnd = if (s.startsWith("//")) s.endOf("/?#", 2) else 0
        val rawAuthority = if (authorityEnd > 2) s.substring(2, authorityEnd) else null
        val pathEnd = s.endOf("?#", authorityEnd)
        val path = s.substring(authorityEnd, pathEnd)
        val queryEnd = s.endOf("#", pathEnd)
        val query = if (pathEnd < s.length && s[pathEnd] == '?') s.substring(pathEnd + 1, queryEnd) else null
        val fragment = if (queryEnd < s.length) s.substring(queryEnd + 1) else null
        val authority = rawAuthority?.let { authorityOf(it) }
        val valid =
            (authorityEnd != s.length || authorityEnd != 2) &&
                (rawAuthority == null || authority != null) &&
                UriChars.isValid(path, UriChars.PATH) &&
                UriChars.isValid(query, UriChars.URIC) &&
                UriChars.isValid(fragment, UriChars.URIC)
        return if (valid) UriRef(scheme, null, authority, path, query, fragment) else null
    }

    private fun String.endOf(
        stops: String,
        from: Int,
    ): Int = indexOfAny(stops.toCharArray(), from).let { if (it < 0) length else it }

    /** `URI.parseAuthority`: server-based if possible, else a registry name, else null (invalid). */
    private fun authorityOf(raw: String): UriAuthority? {
        val regEnd = UriChars.scanEscaped(raw, UriChars.REG_NAME)
        val server = if (regEnd == -1) null else UriHost.server(raw)
        return if (server != null || (regEnd == raw.length)) UriAuthority(raw, server) else null
    }
}

/** `[userInfo@]host[:port]` parsing of the JDK `URI` class (hostname, IPv4 or bracketed IPv6). */
private object UriHost {
    private const val MAX_BYTE = 255
    private const val IPV4_PARTS = 4
    private const val IPV4_BYTES = 4
    private const val IPV6_BYTES = 16
    private const val MAX_HEX_DIGITS = 4

    fun server(authority: String): UriServer? {
        val at = authority.indexOf('@')
        val userInfo = if (at >= 0) authority.substring(0, at) else null
        val rest = authority.substring(at + 1)
        val hostEnd = if (rest.startsWith('[')) ipv6End(rest) else ipv4End(rest).takeIf { it > 0 } ?: hostnameEnd(rest)
        val portText = if (hostEnd > 0) rest.substring(hostEnd) else ""
        // ":" with no digits means no port, as in the JDK.
        val port = if (portText.length <= 1) -1 else portText.drop(1).toIntOrNull()
        val valid =
            UriChars.isValid(userInfo, UriChars.USER_INFO) &&
                hostEnd > 0 &&
                (portText.isEmpty() || portText[0] == ':') &&
                portText.drop(1).all { it in UriChars.DIGIT } &&
                port != null
        return if (valid) UriServer(userInfo, rest.substring(0, hostEnd), port) else null
    }

    /** End of a dotted hostname at the start of [s] (followed by the end or `:`), or -1. */
    private fun hostnameEnd(s: String): Int {
        var p = 0
        var lastLabel = -1
        var more = true
        while (more && p < s.length) {
            val labelEnd = s.runEnd(p, UriChars.ALPHANUM)
            if (labelEnd == p) {
                more = false
            } else {
                lastLabel = p
                p = s.runEnd(labelEnd, UriChars.ALPHANUM + "-")
                // A label may not end with '-'; -1 makes the result invalid below.
                if (s[p - 1] == '-') lastLabel = Int.MIN_VALUE
                more = lastLabel >= 0 && p < s.length && s[p] == '.'
                if (more) p++
            }
        }
        val valid =
            (p == s.length || s[p] == ':') &&
                lastLabel >= 0 &&
                (lastLabel == 0 || UriChars.isLetter(s[lastLabel]))
        return if (valid) p else -1
    }

    private fun String.runEnd(
        from: Int,
        allowed: String,
    ): Int {
        var p = from
        while (p < length && this[p] in allowed) p++
        return p
    }

    private fun isIpv4(s: String): Boolean {
        val parts = s.split('.')
        return parts.size == IPV4_PARTS &&
            parts.all { part ->
                part.isNotEmpty() &&
                    part.all { it in UriChars.DIGIT } &&
                    (part.toIntOrNull() ?: Int.MAX_VALUE) <= MAX_BYTE
            }
    }

    /** End of a dotted-quad IPv4 address at the start of [s] (followed by the end or `:`), or -1. */
    private fun ipv4End(s: String): Int {
        val end = s.runEnd(0, UriChars.DIGIT + ".")
        val valid = end > 0 && isIpv4(s.substring(0, end)) && (end == s.length || s[end] == ':')
        return if (valid) end else -1
    }

    /** End of `[IPv6address(%scope)?]` at the start of [s], or -1. */
    private fun ipv6End(s: String): Int {
        val close = s.indexOf(']')
        val inner = if (close >= 2) s.substring(1, close) else ""
        val scope = if ('%' in inner) inner.substringAfter('%') else null
        val validScope = scope == null || (scope.isNotEmpty() && scope.all { it in UriChars.SCOPE_ID })
        return if (close >= 2 && validScope && isIpv6(inner.substringBefore('%'))) close + 1 else -1
    }

    private fun isIpv6(address: String): Boolean {
        val compressed = "::" in address
        val head = if (compressed) address.substringBefore("::") else address
        val tail = if (compressed) address.substringAfter("::") else ""
        val headBytes =
            if (compressed &&
                head.isEmpty()
            ) {
                0
            } else {
                hexBytes(head, ipv4Allowed = !compressed, ipv4Only = false)
            }
        val tailBytes = if (tail.isEmpty()) 0 else hexBytes(tail, ipv4Allowed = true, ipv4Only = true)
        val bytes = headBytes + tailBytes
        return when {
            headBytes < 0 || tailBytes < 0 -> false
            compressed -> bytes < IPV6_BYTES
            else -> bytes == IPV6_BYTES
        }
    }

    /** Bytes in `h16(:h16)*`, optionally ending in `:IPv4` (or only IPv4 if [ipv4Only]); -1 if malformed. */
    private fun hexBytes(
        s: String,
        ipv4Allowed: Boolean,
        ipv4Only: Boolean,
    ): Int {
        val parts = s.split(':')
        val ipv4 = parts.last().takeIf { ipv4Allowed && '.' in it }
        val groups = if (ipv4 != null) parts.dropLast(1) else parts
        val valid =
            (ipv4 == null || isIpv4(ipv4)) &&
                (groups.isNotEmpty() || (ipv4 != null && ipv4Only)) &&
                groups.all { g -> g.length in 1..MAX_HEX_DIGITS && g.all { it in UriChars.HEX } }
        return if (valid) groups.size * 2 + (if (ipv4 != null) IPV4_BYTES else 0) else -1
    }
}

private val TimeUnits =
    listOf(
        "y" to 31_536_000L,
        "mo" to 2_592_000L,
        "d" to 86_400L,
        "h" to 3_600L,
        "m" to 60L,
    )

/** Port of JS `timeAgo(sec)`, e.g. "5m ago", "3d ago", "just now". */
fun timeAgo(
    epochSec: Long,
    nowEpochSec: Long,
): String {
    val s = maxOf(1L, nowEpochSec - epochSec)
    for ((unit, n) in TimeUnits) if (s >= n) return "${s / n}$unit ago"
    return "just now"
}

private val BlockTag = Regex("""<\s*(p|br|/p|div|/div|li|pre|/pre)\b[^>]*>""", RegexOption.IGNORE_CASE)
private val AnyTag = Regex("""<[^>]*>""")
private val Entity = Regex("""&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);""")
private val Whitespace = Regex("""\s+""")
private val NamedEntities =
    mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ")

private object Radix {
    const val HEX = 16
}

private fun decodeEntity(body: String): String? =
    when {
        body.startsWith("#x", ignoreCase = true) -> body.drop(2).toIntOrNull(Radix.HEX)
        body.startsWith("#") -> body.drop(1).toIntOrNull()
        else -> null
    }?.takeIf { it in 0..CodePoint.MAX }?.let(::codePointToString)
        ?: NamedEntities[body]

private object CodePoint {
    const val MAX = 0x10FFFF
    const val SUPPLEMENTARY_MIN = 0x10000
    const val HIGH_SURROGATE_MIN = 0xD800
    const val LOW_SURROGATE_MIN = 0xDC00
    const val SURROGATE_BITS = 10
    const val LOW_SURROGATE_MASK = 0x3FF
}

/** Like JVM `String(Character.toChars(cp))` for a valid code point: one char, or a surrogate pair. */
private fun codePointToString(cp: Int): String {
    if (cp < CodePoint.SUPPLEMENTARY_MIN) return cp.toChar().toString()
    val v = cp - CodePoint.SUPPLEMENTARY_MIN
    val high = (CodePoint.HIGH_SURROGATE_MIN + (v shr CodePoint.SURROGATE_BITS)).toChar()
    val low = (CodePoint.LOW_SURROGATE_MIN + (v and CodePoint.LOW_SURROGATE_MASK)).toChar()
    return charArrayOf(high, low).concatToString()
}

/** Decodes `&amp;`, `&#x27;`, `&#39;` etc.; unknown entities are left as they are. */
fun decodeHtmlEntities(text: String): String =
    if ('&' !in text) text else Entity.replace(text) { m -> decodeEntity(m.groupValues[1]) ?: m.value }

/**
 * Port of JS `stripHtml(html)` (the DOM's `textContent`): tags removed and entities decoded. Unlike
 * `textContent`, block breaks (`<p>`, `<br>` …) become spaces and whitespace runs collapse, since the
 * result is shown as a one-paragraph excerpt.
 */
fun stripHtml(html: String?): String {
    if (html.isNullOrEmpty()) return ""
    val text = html.replace(BlockTag, " ").replace(AnyTag, "")
    return decodeHtmlEntities(text)
        .replace(Whitespace, " ")
        .trim()
}
