package com.code7.techupdates.data

// A scanner for the few HTML tags the app reads. Pages are untrusted: it goes over them once, by hand. A regex
// here overflowed the stack on malformed tags and took minutes on unclosed comments.

/** One tag: its name in lower case, and its attributes in page order (names in lower case, null without a value). */
internal class HtmlTag(
    val name: String,
    val attributes: List<Pair<String, String?>>,
) {
    /** The first value of [attribute], or null. */
    operator fun get(attribute: String): String? = attributes.firstOrNull { it.first == attribute }?.second
}

private object Comment {
    const val START = "<!--"
    const val END = "-->"
}

/** Elements whose content is not markup. */
private val RawText = listOf("script", "style")

/**
 * The opening tags named in [names] (lower case), in page order, outside comments. With [skipRawText] also
 * outside scripts and styles.
 */
internal fun htmlTags(
    html: String,
    names: Set<String>,
    skipRawText: Boolean = false,
): Sequence<HtmlTag> =
    sequence {
        var i = html.indexOf('<')
        while (i >= 0) {
            var next = i + 1
            if (html.startsWith(Comment.START, i)) {
                // An unclosed comment hides the rest of the page.
                next = html.after(Comment.END, i + Comment.START.length)
            } else {
                val raw = if (skipRawText) RawText.firstOrNull { html.isTag(i, it) } else null
                val name = names.firstOrNull { html.isTag(i, it) }
                if (raw != null) {
                    next = html.after("</$raw", i + 1)
                } else if (name != null) {
                    val scanner = AttributeScanner(html, i + 1 + name.length)
                    yield(HtmlTag(name, scanner.read()))
                    next = scanner.position
                }
            }
            i = html.indexOf('<', next)
        }
    }

/** The index after the next [end] from [from], or the length of the text. */
private fun String.after(
    end: String,
    from: Int,
): Int = indexOf(end, from, ignoreCase = true).let { if (it < 0) length else it + end.length }

private fun String.isTag(
    at: Int,
    name: String,
): Boolean {
    val after = getOrNull(at + 1 + name.length) ?: return false
    return startsWith(name, at + 1, ignoreCase = true) && (after.isWhitespace() || after == '/' || after == '>')
}

/** Reads the attributes of one tag, from just after its name to its `>` (or the end of the page). */
private class AttributeScanner(
    private val html: String,
    var position: Int,
) {
    fun read(): List<Pair<String, String?>> {
        val attributes = mutableListOf<Pair<String, String?>>()
        skip { it.isWhitespace() || it == '/' }
        while (position < html.length && html[position] != '>') {
            val name = nameAt()
            attributes += name to valueAt()
            skip { it.isWhitespace() || it == '/' }
        }
        return attributes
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
