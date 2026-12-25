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

// The look-behind lets a name start only once, so a huge tag without values is not scanned over and over.
private val Attribute = Regex("""(?<![^\s=/"'])([^\s=/"']+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")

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
        val attributes =
            Attribute.findAll(inner, name.length).associate { match ->
                val (key, double, single) = match.destructured
                key to decodeFeedEntities(double.ifEmpty { single })
            }
        return XmlToken.Start(name, attributes, selfClosing)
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
