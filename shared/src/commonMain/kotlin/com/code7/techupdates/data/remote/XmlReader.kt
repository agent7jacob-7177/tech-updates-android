package com.code7.techupdates.data.remote

/** One piece of an XML document. */
internal sealed interface XmlToken {
    class Start(
        val name: String,
        val attributes: Map<String, String>,
        val selfClosing: Boolean,
    ) : XmlToken

    class End(
        val name: String,
    ) : XmlToken

    /** Character data as written: [decoded] resolves entities, except in a CDATA section. */
    class Text(
        private val raw: String,
        private val cdata: Boolean,
    ) : XmlToken {
        fun decoded(): String = if (cdata) raw else decodeFeedEntities(raw)
    }
}

/**
 * The `name="value"` pairs of a tag from index [from]; anything else in it is skipped. Scanned by hand: a regex with
 * a look-behind does this in linear time on the JVM, but rescans the tag for every attribute on Kotlin/Native.
 */
private fun attributesOf(
    tag: String,
    from: Int,
): Map<String, String> {
    val found = LinkedHashMap<String, String>()
    var at = from
    while (at < tag.length) {
        val nameEnd = tag.skipFrom(at) { !it.isWhitespace() && it !in "=/\"'" }
        val equals = if (nameEnd > at) tag.skipFrom(nameEnd) { it.isWhitespace() } else -1
        val open = if (tag.getOrNull(equals) == '=') tag.skipFrom(equals + 1) { it.isWhitespace() } else -1
        val quote = tag.getOrNull(open)?.takeIf { it == '"' || it == '\'' }
        val close = if (quote == null) -1 else tag.indexOf(quote, open + 1)
        at =
            if (close < 0) {
                maxOf(nameEnd, at + 1)
            } else {
                found[tag.substring(at, nameEnd)] = decodeFeedEntities(tag.substring(open + 1, close))
                close + 1
            }
    }
    return found
}

/** The first index at or after [start] whose character is not [skipped]. */
private inline fun String.skipFrom(
    start: Int,
    skipped: (Char) -> Boolean,
): Int {
    var at = start
    while (at < length && skipped(this[at])) at++
    return at
}

/**
 * A forward-only, lenient XML tokenizer for feeds. Comments, processing instructions and the whole DOCTYPE
 * (with any internal subset) are skipped, so no DTD is read and only the predefined, numeric and HTML
 * entities exist: nothing expands and nothing is loaded from outside the document.
 */
internal class XmlReader(
    private val xml: String,
) {
    private var pos = 0

    /** The next token, or null at the end of the document or at markup that never ends. */
    fun next(): XmlToken? {
        var token: XmlToken? = null
        while (token == null && pos < xml.length) {
            token =
                when {
                    xml.startsWith("<!--", pos) -> skipPast("-->")
                    xml.startsWith(CDATA_OPEN, pos) -> cdata()
                    xml.startsWith("<!", pos) -> skipDeclaration()
                    xml.startsWith("<?", pos) -> skipPast("?>")
                    xml.startsWith("</", pos) -> endTag()
                    xml[pos] == '<' && startsName(pos + 1) -> startTag()
                    else -> text()
                }
        }
        return token
    }

    private fun startsName(at: Int): Boolean =
        xml.getOrNull(at)?.let { it.isLetter() || it == '_' || it == ':' } == true

    /** Moves past [end] (or to the end of the document); always null, so reading goes on. */
    private fun skipPast(end: String): XmlToken? {
        val at = xml.indexOf(end, pos + 2)
        pos = if (at < 0) xml.length else at + end.length
        return null
    }

    private fun cdata(): XmlToken {
        val from = pos + CDATA_OPEN.length
        val at = xml.indexOf("]]>", from)
        val to = if (at < 0) xml.length else at
        pos = if (at < 0) xml.length else at + "]]>".length
        return XmlToken.Text(xml.substring(from, to), cdata = true)
    }

    /** `<!DOCTYPE …>`, including a `[ … ]` subset whose quoted values may hold `>` or `]`. */
    private fun skipDeclaration(): XmlToken? {
        var depth = 0
        var quote: Char? = null
        var i = pos + 2
        while (i < xml.length) {
            val c = xml[i]
            when {
                quote != null -> if (c == quote) quote = null
                c == '"' || c == '\'' -> quote = c
                c == '[' -> depth++
                c == ']' -> depth--
                c == '>' && depth <= 0 -> break
            }
            i++
        }
        pos = minOf(i + 1, xml.length)
        return null
    }

    private fun text(): XmlToken {
        val next = xml.indexOf('<', pos + 1)
        val end = if (next < 0) xml.length else next
        val token = XmlToken.Text(xml.substring(pos, end), cdata = false)
        pos = end
        return token
    }

    private fun endTag(): XmlToken? {
        val close = xml.indexOf('>', pos)
        if (close < 0) {
            pos = xml.length
            return null
        }
        val name = xml.substring(pos + 2, close).trim()
        pos = close + 1
        return XmlToken.End(name)
    }

    private fun startTag(): XmlToken? {
        val close = tagEnd()
        if (close < 0) {
            pos = xml.length
            return null
        }
        val selfClosing = xml[close - 1] == '/'
        val inner = xml.substring(pos + 1, if (selfClosing) close - 1 else close)
        pos = close + 1
        val name = inner.takeWhile { !it.isWhitespace() && it != '/' }
        return XmlToken.Start(name, attributesOf(inner, name.length), selfClosing)
    }

    /** Index of the `>` ending the tag at [pos], skipping quoted attribute values; -1 if there is none. */
    private fun tagEnd(): Int {
        var quote: Char? = null
        var previous = ' '
        for (i in pos + 1 until xml.length) {
            val c = xml[i]
            when {
                quote != null -> if (c == quote) quote = null
                (c == '"' || c == '\'') && previous == '=' -> quote = c
                c == '>' -> return i
            }
            if (!c.isWhitespace()) previous = c
        }
        return -1
    }

    private companion object {
        const val CDATA_OPEN = "<![CDATA["
    }
}
