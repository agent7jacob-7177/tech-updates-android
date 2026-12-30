package com.code7.techupdates.data.remote

/**
 * Tells a reader copy of a whole web page (menus, forms, ads before the article) from a copy of the article
 * (docs/ARCHITECTURE.md, "Article cache"). The input is a stranger's page: plain scanning only, no regular
 * expressions.
 */
internal object PageCopy {
    /** This many links before the first paragraph mean menus. */
    const val MENU_LINKS = 10

    /** A line with this many words outside links is the first paragraph. */
    const val PARAGRAPH_WORDS = 25

    /** An article-only copy with fewer words has lost the article. */
    const val MIN_ARTICLE_WORDS = 100

    /** True when [markdown] has [MENU_LINKS] or more links (images not counted) before its first paragraph. */
    fun startsWithMenus(markdown: String): Boolean {
        var links = 0
        for (line in markdown.lineSequence()) {
            val scanned = scan(line)
            if (words(scanned.outsideLinks) >= PARAGRAPH_WORDS) break
            links += scanned.links
            if (links >= MENU_LINKS) return true
        }
        return false
    }

    /** The words a reader sees: link texts count, addresses and pictures do not. */
    fun wordCount(markdown: String): Int = markdown.lineSequence().sumOf { words(scan(it).visible) }

    private class Line(
        val visible: CharSequence,
        val outsideLinks: CharSequence,
        val links: Int,
    )

    /** Where a "[" still open stands in both texts, and whether it starts a picture. */
    private class Open(
        val visible: Int,
        val outside: Int,
        val picture: Boolean,
    )

    private fun scan(line: String): Line {
        val closing = closingParentheses(line)
        val visible = StringBuilder()
        val outside = StringBuilder()
        val open = ArrayDeque<Open>()
        var links = 0
        var at = 0
        while (at < line.length) {
            val char = line[at]
            val start = if (char == ']') open.removeLastOrNull() else null
            val end = if (start != null && line.getOrNull(at + 1) == '(') closing[at + 1] else null
            if (start != null && end != null) {
                if (start.picture) {
                    // From the "!" on: a picture's description is not text.
                    visible.setLength(start.visible - 1)
                    outside.setLength(start.outside - 1)
                } else {
                    visible[start.visible] = ' '
                    outside.setLength(start.outside)
                    links++
                }
                at = end + 1
            } else {
                if (char == '[') {
                    open.addLast(Open(visible.length, outside.length, picture = line.getOrNull(at - 1) == '!'))
                }
                visible.append(char)
                outside.append(char)
                at++
            }
        }
        return Line(visible, outside, links)
    }

    /** For each "(" that is closed on this line: where its ")" is. Addresses may hold parentheses of their own. */
    private fun closingParentheses(line: String): Map<Int, Int> {
        val closing = HashMap<Int, Int>()
        val open = ArrayDeque<Int>()
        line.forEachIndexed { at, char ->
            if (char == '(') {
                open.addLast(at)
            } else if (char == ')') {
                open.removeLastOrNull()?.let { closing[it] = at }
            }
        }
        return closing
    }

    /** Runs of non-space characters with a letter or digit: list bullets and table bars are not words. */
    private fun words(text: CharSequence): Int {
        var count = 0
        var counted = false
        for (char in text) {
            if (char.isWhitespace()) {
                counted = false
            } else if (!counted && char.isLetterOrDigit()) {
                counted = true
                count++
            }
        }
        return count
    }
}
