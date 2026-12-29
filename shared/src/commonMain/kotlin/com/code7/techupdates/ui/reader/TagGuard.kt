package com.code7.techupdates.ui.reader

import org.intellij.markdown.parser.markerblocks.providers.HtmlBlockProvider

/**
 * The Markdown parser finds HTML blocks with a regex that recurses once per attribute of a tag
 * opening a line. On iOS about 170 of them overflow the parser's thread and end the app, with or
 * without a closing `>`. A zero-width space before such a `<` keeps that regex away from it. It does
 * not show, also where the line belongs to code, where an entity or a backslash would.
 *
 * Lines of a fence that starts at the margin are left alone. The fence is only trusted while no
 * earlier line could have opened an HTML block, where three backticks open nothing.
 */
internal fun guardLongTags(markdown: String): String {
    var fence = ""
    var sawTag = false
    return markdown.split('\n').joinToString("\n") { line ->
        if (fence.isNotEmpty()) {
            if (closesFence(line, fence)) fence = ""
            line
        } else {
            if (!sawTag) fence = openedFence(line)
            var start = 0
            while (start < line.length && line[start] in Guard.LINE_PREFIX) start++
            if (line.getOrNull(start) != '<') {
                line
            } else {
                sawTag = true
                if (hasTooManyAttributes(line, start + 1)) {
                    line.substring(0, start) + Guard.ZERO_WIDTH_SPACE + line.substring(start)
                } else {
                    line
                }
            }
        }
    }
}

/** The backticks or tildes of the fence that [line] opens, or "". */
private fun openedFence(line: String): String {
    val run = line.takeWhile { it == line[0] }
    val opens = run.length >= Guard.FENCE_LENGTH && run[0] in "`~" && line.indexOf('`', run.length) < 0
    return if (opens) run else ""
}

private fun closesFence(
    line: String,
    fence: String,
): Boolean {
    val run = line.trim()
    val indent = line.indexOfFirst { it != ' ' }
    return indent <= Guard.FENCE_LENGTH && run.startsWith(fence) && run.all { it == fence[0] }
}

/** Whether a tag name at [from] is followed by [Guard.MAX_ATTRIBUTES] or more, in one pass. */
private fun hasTooManyAttributes(
    line: String,
    from: Int,
): Boolean {
    var at = recursingNameEnd(line, from)
    var count = 0
    while (at >= 0 && count < Guard.MAX_ATTRIBUTES) {
        val attribute = line.skip(at) { it in Guard.SPACES }
        at = if (attribute > at) nameEnd(line, attribute) else -1
        if (at >= 0) {
            val end = valueEnd(line, at)
            // The regex lets a tab into an unquoted value, and backtracks to read it as one more attribute.
            val hidden = hiddenAttributes(line, at, end)
            count += 1 + hidden
            at = end
        }
    }
    return count >= Guard.MAX_ATTRIBUTES
}

private fun hiddenAttributes(
    line: String,
    from: Int,
    end: Int,
): Int {
    if (end <= from) return 0
    val value = line.substring(from, end).trim()
    return value.count { it == '\t' }
}

/** The end of the tag name at [from], or -1 if there is none that reaches the recursing part of the regex. */
private fun recursingNameEnd(
    line: String,
    from: Int,
): Int {
    val end = line.skip(from) { it.isLetterOrDigit() || it == '-' }
    val name = line.substring(from, end)
    // Block tags such as `<div ` are recognised before that part.
    val block = line.getOrNull(end) == ' ' && name.lowercase() in BlockTags
    return if (name.firstOrNull()?.isLetter() == true && !block) end else -1
}

/** The end of the attribute name at [from], or -1 if none starts there. */
private fun nameEnd(
    line: String,
    from: Int,
): Int {
    val starts = line.getOrNull(from)?.let { it.isLetter() || it == ':' || it == '_' } == true
    return if (starts) line.skip(from) { it.isLetterOrDigit() || it in "_.:-" } else -1
}

/** Where the `=value` after an attribute name ending at [from] ends; [from] without one, -1 if unclosed. */
private fun valueEnd(
    line: String,
    from: Int,
): Int {
    val equals = line.skip(from) { it in Guard.SPACES }
    val value = line.skip(equals + 1) { it in Guard.SPACES }
    val quote = line.getOrNull(value)
    return when {
        line.getOrNull(equals) != '=' -> from
        quote == '"' || quote == '\'' -> line.indexOf(quote, value + 1).let { if (it < 0) -1 else it + 1 }
        else -> line.skip(value) { it !in Guard.UNQUOTED_END }
    }
}

private inline fun String.skip(
    from: Int,
    predicate: (Char) -> Boolean,
): Int {
    var at = from
    while (at < length && predicate(this[at])) at++
    return at
}

private object Guard {
    /** Far below the 170 or so that crash, far above what real tags carry. */
    const val MAX_ATTRIBUTES = 32
    const val FENCE_LENGTH = 3
    const val ZERO_WIDTH_SPACE = '\u200B'
    const val SPACES = " \t\r\u000B\u000C"
    const val UNQUOTED_END = " \"'=<>`"

    /** What can stand before a block's first character: indentation, quote, list and task markers. */
    const val LINE_PREFIX = " \t>-*+.)[]xX0123456789"
}

private val BlockTags = HtmlBlockProvider.TAG_NAMES.split(", ").toSet() + setOf("script", "style")
