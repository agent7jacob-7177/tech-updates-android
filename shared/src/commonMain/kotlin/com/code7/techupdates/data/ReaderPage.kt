package com.code7.techupdates.data

import com.code7.techupdates.data.remote.ReaderApi

/** What one answer of the reader service says about a site. */
internal enum class PageAnswer {
    /** Article text. */
    TEXT,

    /** The site keeps the reader out: it refused, or showed a consent wall, a bot check or almost no text. */
    NO_TEXT,

    /** Nothing about the site: the page is gone or very short, or the site has trouble. */
    NO_ANSWER,
}

/**
 * The rule for "this answer is an article" (docs/ARCHITECTURE.md, "The site check"). The input is a stranger's
 * page: plain scanning only, no regular expressions.
 */
internal object ReaderPage {
    /** Paragraph text a page needs; a teaser or an error page has less. */
    const val MIN_TEXT_CHARS = 400

    /** Less than this is no text at all. */
    const val MIN_ANY_TEXT_CHARS = 100

    /** A shorter page that speaks of robots or JavaScript is a bot check, not an article about them. */
    const val MAX_BOT_CHECK_CHARS = 2_000

    /** Shorter lines are menus, buttons and captions. */
    const val MIN_LINE_CHARS = 40

    private const val MAX_SCANNED_CHARS = 200_000
    private const val TARGET_ERROR = "warning: target url returned error "
    private val refusals = setOf(401, 403, 451)

    private val botChecks =
        listOf(
            "verify you are human",
            "verify that you are human",
            "verifying you are human",
            "are you a robot",
            "not a robot",
            "checking your browser",
            "checking if the site connection is secure",
            "just a moment...",
            "enable javascript and cookies",
            "please enable javascript",
            "unusual traffic from your",
            "access denied",
        )

    private val consentWalls =
        listOf(
            "we value your privacy",
            "before you continue",
            "we use cookies",
            "uses cookies",
            "accept all",
            "reject all",
            "manage preferences",
            "consent to the use",
        )

    /** In a consent wall's own paragraphs; on such a page they do not count as article text. */
    private val consentWords = listOf("cookie", "consent", "partners", "personal data", "privacy")

    fun read(body: String): PageAnswer {
        val page = body.take(MAX_SCANNED_CHARS)
        val marker = page.indexOf(ReaderApi.MARKER)
        val header = if (marker >= 0) page.substring(0, marker).lowercase() else ""
        val text = if (marker >= 0) page.substring(marker + ReaderApi.MARKER.length) else page
        val error = targetError(header)
        return when {
            error in refusals || "requiring captcha" in header -> PageAnswer.NO_TEXT
            isWall(header, text.lowercase()) -> PageAnswer.NO_TEXT
            error != null -> PageAnswer.NO_ANSWER
            else -> byLength(paragraphs(text).sumOf { it.length })
        }
    }

    /** A little text may be a teaser or a short post: that does not say that the site refuses. */
    private fun byLength(chars: Int): PageAnswer =
        when {
            chars < MIN_ANY_TEXT_CHARS -> PageAnswer.NO_TEXT
            chars < MIN_TEXT_CHARS -> PageAnswer.NO_ANSWER
            else -> PageAnswer.TEXT
        }

    private fun targetError(header: String): Int? {
        val at = header.indexOf(TARGET_ERROR)
        if (at < 0) return null
        return header.substring(at + TARGET_ERROR.length).takeWhile { it.isDigit() }.toIntOrNull()
    }

    private fun isWall(
        header: String,
        text: String,
    ): Boolean {
        val all = header + text
        val bot = botChecks.any { it in all }
        val consent = consentWalls.any { it in all }
        val lines = if (bot || consent) paragraphs(text) else emptyList()
        val botCheck = bot && lines.sumOf { it.length } < MAX_BOT_CHECK_CHARS
        val own = lines.filterNot { line -> consentWords.any { it in line } }
        return botCheck || (consent && own.sumOf { it.length } < MIN_TEXT_CHARS)
    }

    /** The lines that read as running text: long enough, and not mostly links. */
    private fun paragraphs(markdown: String): List<String> =
        markdown.lineSequence().mapNotNull { paragraph(it.trim()) }.toList()

    private fun paragraph(line: String): String? {
        val source = withoutPictures(line)
        val plain = StringBuilder()
        var linked = 0
        // Where the last "[" still open stands in [plain].
        var open = -1
        var at = 0
        while (at < source.length) {
            val end = if (open >= 0 && source.startsWith("](", at)) source.indexOf(')', at) else -1
            if (end >= 0) {
                plain.deleteAt(open)
                linked += plain.length - open
                open = -1
                at = end + 1
            } else {
                if (source[at] == '[') open = plain.length
                plain.append(source[at])
                at++
            }
        }
        val text = plain.toString().trim()
        return text.takeIf { it.length >= MIN_LINE_CHARS && linked * 2 <= text.length }?.lowercase()
    }

    /** Without `![description](address)`: a picture's description is not article text. */
    private fun withoutPictures(line: String): String {
        val rest = StringBuilder()
        var at = 0
        while (at < line.length) {
            val start = line.indexOf("![", at)
            val middle = if (start >= 0) line.indexOf("](", start) else -1
            val end = if (middle >= 0) line.indexOf(')', middle) else -1
            if (end < 0) break
            rest.append(line, at, start)
            at = end + 1
        }
        return rest.append(line, at, line.length).toString()
    }
}
