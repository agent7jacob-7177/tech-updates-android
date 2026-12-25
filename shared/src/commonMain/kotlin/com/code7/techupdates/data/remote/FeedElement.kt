package com.code7.techupdates.data.remote

/** XML namespaces feeds use. */
internal object FeedNamespace {
    const val ATOM = "http://www.w3.org/2005/Atom"
    const val RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#"
    const val DC = "http://purl.org/dc/elements/1.1/"

    /** Usual prefixes, for feeds that use one without declaring it. */
    val Usual = mapOf("atom" to ATOM, "rdf" to RDF, "dc" to DC)

    /** More prefixes than any feed declares; every tag that declares one copies the map, so it must stay small. */
    const val MAX_PREFIXES = 100
}

internal enum class FeedFormat { RSS, RDF, ATOM }

/** An open element, with its names resolved. */
internal class FeedElement(
    val rawName: String,
    val namespace: String,
    val name: String,
    val attributes: Map<String, String>,
    /** Prefix to namespace in scope; "" is the default namespace. */
    val scope: Map<String, String>,
    /** What relative links are resolved against (`xml:base`). */
    val base: String,
)

internal fun feedElement(
    tag: XmlToken.Start,
    parent: FeedElement?,
    documentUrl: String,
): FeedElement {
    val declared =
        tag.attributes
            .filterKeys { it == "xmlns" || it.startsWith("xmlns:") }
            .mapKeys { it.key.substringAfter(':', "") }
    val inherited = parent?.scope ?: FeedNamespace.Usual
    val tooMany = inherited.size + declared.size > FeedNamespace.MAX_PREFIXES
    val scope = if (declared.isEmpty() || tooMany) inherited else inherited + declared
    val prefix = tag.name.substringBefore(':', "")
    val parentBase = parent?.base ?: documentUrl
    return FeedElement(
        rawName = tag.name,
        namespace = scope[prefix] ?: prefix,
        name = tag.name.substringAfter(':'),
        attributes = tag.attributes,
        scope = scope,
        base = tag.attributes["xml:base"]?.let { resolveUrl(it, parentBase) } ?: parentBase,
    )
}

/** The format a document with this root element is in, or null when it is not a feed. */
internal fun feedFormatOf(root: FeedElement): FeedFormat? =
    when {
        root.name == "rss" -> FeedFormat.RSS
        root.name == "RDF" && root.namespace == FeedNamespace.RDF -> FeedFormat.RDF
        root.name == "feed" && (root.namespace == FeedNamespace.ATOM || root.namespace == "") -> FeedFormat.ATOM
        else -> null
    }
