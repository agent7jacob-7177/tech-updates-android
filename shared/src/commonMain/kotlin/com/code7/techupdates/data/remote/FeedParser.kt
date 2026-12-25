package com.code7.techupdates.data.remote

/**
 * RSS 2.0, RSS 1.0 and Atom, read by a small parser of our own (see "Feed parser" in docs/ARCHITECTURE.md).
 * The document must be well formed enough to close its root element; a cut-off one is not a feed.
 */
class XmlFeedParser : FeedParser {
    override fun parse(
        body: ByteArray,
        contentType: String?,
        baseUrl: String,
    ): ParsedFeed? =
        // The contract is "never throws": whatever a hostile document breaks here means "not a feed".
        runCatching { read(XmlReader(decodeFeedBytes(body, contentType)), FeedBuilder(baseUrl)) }.getOrNull()

    private fun read(
        reader: XmlReader,
        feed: FeedBuilder,
    ): ParsedFeed? {
        var token = reader.next()
        while (token != null && !feed.done) {
            when (token) {
                is XmlToken.Start -> {
                    feed.start(token)
                    if (token.selfClosing) feed.end(token.name)
                }

                is XmlToken.End -> {
                    feed.end(token.name)
                }

                is XmlToken.Text -> {
                    feed.text(token)
                }
            }
            token = if (feed.rejected) null else reader.next()
        }
        return if (feed.done) feed.build() else null
    }
}

private object Bounds {
    /** Deeper than any feed; stops a hostile document from making end tags expensive. */
    const val DEPTH = 256

    /** No title, address or name is longer; the rest of a field is dropped before the text is worked on. */
    const val FIELD_CHARS = 4096
}

/** Turns [XmlToken]s into a [ParsedFeed], keeping only the few fields the app shows. */
internal class FeedBuilder(
    private val documentUrl: String,
) {
    private val stack = ArrayList<FeedElement>()
    private var format: FeedFormat? = null
    private var rootDefaultNamespace = ""
    private val channel = FeedDraft()
    private val items = mutableListOf<FeedDraft>()
    private var item: FeedDraft? = null
    private var itemDepth = 0

    private val captured = StringBuilder()
    private var captureDepth = 0
    private var capture: FieldStore? = null

    /** The root element was closed. */
    var done = false
        private set

    /** Not a feed: stop reading. */
    var rejected = false
        private set

    fun start(tag: XmlToken.Start) {
        val element = feedElement(tag, stack.lastOrNull(), documentUrl)
        stack.add(element)
        if (stack.size == 1) {
            format = feedFormatOf(element)
            rootDefaultNamespace = element.scope[""].orEmpty()
        }
        rejected = format == null || stack.size > Bounds.DEPTH
        if (rejected || capture != null) return
        if (item == null && isItem(element)) {
            startItem(element)
        } else {
            fieldStore(element)?.let {
                capture = it
                captureDepth = stack.size
            }
        }
    }

    fun end(rawName: String) {
        val index = stack.indexOfLast { it.rawName == rawName }
        if (index < 0) return
        while (stack.size > index) close()
        done = stack.isEmpty()
    }

    fun text(token: XmlToken.Text) {
        val room = Bounds.FIELD_CHARS - captured.length
        if (capture != null && room > 0) captured.append(token.decoded().take(room))
    }

    fun build(): ParsedFeed = parsedFeed(format, channel, items, documentUrl)

    private fun close() {
        val depth = stack.size
        stack.removeAt(depth - 1)
        if (depth == captureDepth) {
            capture?.invoke(captured.toString())
            capture = null
            captureDepth = 0
            captured.clear()
        }
        if (depth == itemDepth) {
            item?.let(items::add)
            item = null
            itemDepth = 0
        }
    }

    /** Whether [element] belongs to the feed format itself, not to an extension such as `media:`. */
    private fun isCore(element: FeedElement): Boolean =
        // RSS 2.0 has no namespace (or declares a default one); RSS 1.0 is the root's default namespace.
        element.namespace == rootDefaultNamespace ||
            (format == FeedFormat.ATOM && element.namespace == FeedNamespace.ATOM)

    private fun isItem(element: FeedElement): Boolean =
        isCore(element) && element.name == if (format == FeedFormat.ATOM) "entry" else "item"

    private fun startItem(element: FeedElement) {
        itemDepth = stack.size
        item =
            FeedDraft().apply {
                element.attributes.forEach { (key, value) ->
                    if (key.substringAfter(':') == "about") put("about", value.trim())
                }
            }
    }

    /** What to do with the text of [element], or null when it is not a field. */
    private fun fieldStore(element: FeedElement): FieldStore? {
        val parent = stack.getOrNull(stack.size - 2) ?: return null
        val current = item
        val feedLevel =
            if (format == FeedFormat.ATOM) stack.size == 2 else parent.name == "channel" && isCore(parent)
        val target =
            when {
                current != null && stack.size == itemDepth + 1 -> current
                current == null && feedLevel -> channel
                else -> null
            }
        return when {
            target == null -> authorName(element, parent)
            element.namespace == FeedNamespace.DC -> dublinCoreField(element, target)
            !isCore(element) -> null
            format == FeedFormat.ATOM -> atomField(element, target)
            else -> rssField(element, target)
        }
    }

    /** Atom's `author/name`, of an entry or of the whole feed. */
    private fun authorName(
        element: FeedElement,
        parent: FeedElement,
    ): FieldStore? {
        if (format != FeedFormat.ATOM || element.name != "name" || parent.name != "author") return null
        val current = item
        val ownerDepth = stack.size - 2
        val target =
            when {
                current != null && ownerDepth == itemDepth -> current
                current == null && ownerDepth == 1 -> channel
                else -> null
            }
        return target?.let { draft -> { draft.put("author", plainText(it)) } }
    }
}
