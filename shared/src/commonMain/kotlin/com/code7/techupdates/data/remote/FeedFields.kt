package com.code7.techupdates.data.remote

// Which elements of a channel, item or entry are read, and how their text becomes plain text.

private val InlineTag = Regex("""</?(?:i|em|b|strong|code|sup|sub|span)(?:\s[^<>]*)?/?>""", RegexOption.IGNORE_CASE)
private val HtmlTag = Regex("""<[a-zA-Z/!][^<>]*>""")
private val Whitespace = Regex("""\s+""")

/** The fields of one item or entry, or of the feed itself; the first value of each wins. */
internal class FeedDraft {
    private val values = mutableMapOf<String, String>()

    fun put(
        key: String,
        value: String,
    ) {
        if (value.isNotBlank() && key !in values) values[key] = value
    }

    operator fun get(key: String): String? = values[key]
}

/** Stores an element's text into a draft. */
internal typealias FieldStore = (String) -> Unit

internal fun plainText(text: String): String = text.replace(Whitespace, " ").trim()

/** A field of Dublin Core, in any format. */
internal fun dublinCoreField(
    element: FeedElement,
    target: FeedDraft,
): FieldStore? =
    when (element.name) {
        "creator" -> ({ target.put("creator", plainText(decodeFeedEntities(it))) })
        "date" -> ({ target.put("date", it.trim()) })
        else -> null
    }

/** A field of RSS 2.0 or RSS 1.0. */
internal fun rssField(
    element: FeedElement,
    target: FeedDraft,
): FieldStore? =
    when (element.name) {
        "title" -> {
            // Often escaped twice, so entities are decoded once more; only formatting tags are dropped.
            { target.put("title", plainText(decodeFeedEntities(it.replace(InlineTag, "")))) }
        }

        "link" -> {
            target.put("link.base", element.base)
            ({ target.put("link", it.trim()) })
        }

        "guid" -> {
            if (element.attributes["isPermaLink"].equals("false", ignoreCase = true)) target.put("opaque", "true")
            ({ target.put("guid", it.trim()) })
        }

        "author" -> {
            { target.put("author", rssAuthor(it)) }
        }

        "pubDate" -> {
            { target.put("published", it.trim()) }
        }

        else -> {
            null
        }
    }

/** A field of Atom; a link is taken from the tag itself. */
internal fun atomField(
    element: FeedElement,
    target: FeedDraft,
): FieldStore? =
    when (element.name) {
        "title" -> {
            val html = element.attributes["type"] == "html"
            ({ target.put("title", plainText(if (html) decodeFeedEntities(it.replace(HtmlTag, "")) else it)) })
        }

        "link" -> {
            atomLink(element, target)
            null
        }

        "id" -> {
            { target.put("guid", it.trim()) }
        }

        "published" -> {
            { target.put("published", it.trim()) }
        }

        "updated" -> {
            { target.put("date", it.trim()) }
        }

        else -> {
            null
        }
    }

/** The page the entry is about: `rel="alternate"` (the default), an HTML one before other types. */
private fun atomLink(
    element: FeedElement,
    target: FeedDraft,
) {
    val rel = element.attributes["rel"]
    val href = element.attributes["href"].orEmpty()
    if (href.isBlank() || (rel != null && rel != "alternate")) return
    val type = element.attributes["type"]
    val key = if (type == null || type.contains("html")) "link" else "otherLink"
    if (target[key] == null) {
        target.put(key, href)
        target.put("$key.base", element.base)
    }
}

/**
 * The name in `editor@example.org (Jane Doe)`, the RSS 2.0 form of `author`; "" for an address alone.
 * Plain searches, not a regex: one backtracks for minutes on a crafted value of a few kilobytes.
 */
private fun rssAuthor(text: String): String {
    val value = plainText(decodeFeedEntities(text))
    val open = value.indexOf('(')
    return when {
        open > 0 && value.endsWith(')') && isEmail(value.substring(0, open).trim(), needsDot = false) -> {
            value.substring(open + 1, value.lastIndex).trim()
        }

        isEmail(value, needsDot = true) -> {
            ""
        }

        else -> {
            value
        }
    }
}

private fun isEmail(
    text: String,
    needsDot: Boolean,
): Boolean {
    val at = text.indexOf('@')
    return at > 0 && at < text.lastIndex && ' ' !in text && (!needsDot || text.indexOf('.', at) > 0)
}
