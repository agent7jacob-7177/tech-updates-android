package com.code7.techupdates.domain

/**
 * Whether a headline has a keyword of an own topic (docs/TOPICS_PLAN.md, rule 4): as a whole word or phrase, ignoring
 * case, also with `s` or `es` at the end. A boundary is the start, the end or a character that is no letter or digit.
 * Runs of white space count as one space. A keyword in a script written without spaces matches anywhere.
 * Written by hand, so that `c++` or `.net` need no escaping and a long title costs one pass per keyword.
 */
object KeywordMatch {
    fun matches(
        title: String,
        keyword: String,
    ): Boolean = matchesAny(title, listOf(keyword))

    fun matchesAny(
        title: String,
        keywords: List<String>,
    ): Boolean {
        val text = collapseSpaces(title)
        return keywords.any { contains(text, collapseSpaces(it)) }
    }

    /** [text] trimmed, with each run of white space as one space. */
    fun collapseSpaces(text: String): String {
        val out = StringBuilder(text.length)
        var space = false
        for (char in text) {
            if (char.isWhitespace()) {
                space = out.isNotEmpty()
            } else {
                if (space) out.append(' ')
                space = false
                out.append(char)
            }
        }
        return out.toString()
    }

    private fun contains(
        text: String,
        word: String,
    ): Boolean {
        val anywhere = word.any(::isUnspaced)

        fun stands(at: Int) = anywhere || (isBoundary(text, at - 1) && endsWord(text, at + word.length))

        var at = if (word.isEmpty()) -1 else text.indexOf(word, ignoreCase = true)
        while (at >= 0 && !stands(at)) at = text.indexOf(word, at + 1, ignoreCase = true)
        return at >= 0
    }

    private fun endsWord(
        text: String,
        end: Int,
    ): Boolean =
        isBoundary(text, end) ||
            (text.regionMatches(end, "s", 0, 1, ignoreCase = true) && isBoundary(text, end + 1)) ||
            (text.regionMatches(end, "es", 0, 2, ignoreCase = true) && isBoundary(text, end + 2))

    private fun isBoundary(
        text: String,
        index: Int,
    ): Boolean = text.getOrNull(index)?.isLetterOrDigit() != true

    private fun isUnspaced(char: Char): Boolean = UNSPACED.any { char in it }

    /** Thai, Lao, Myanmar, Khmer, Japanese kana, Han (with the surrogates of its supplementary plane). */
    private val UNSPACED =
        listOf(
            '\u0E00'..'\u0EFF',
            '\u1000'..'\u109F',
            '\u1780'..'\u17FF',
            '\u3005'..'\u3007',
            '\u3040'..'\u30FF',
            '\u31F0'..'\u31FF',
            '\u3400'..'\u4DBF',
            '\u4E00'..'\u9FFF',
            '\uD840'..'\uD87F',
            '\uF900'..'\uFAFF',
            '\uFF66'..'\uFF9F',
        )
}
