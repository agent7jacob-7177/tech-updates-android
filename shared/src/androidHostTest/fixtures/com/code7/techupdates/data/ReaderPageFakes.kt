package com.code7.techupdates.data

/** Invented reader copies for the rule that cuts off menus (task 3194). */
object ReaderPageFakes {
    private const val SENTENCE = "The invented lighthouse keeper counted every passing boat and wrote its name down."

    /** [links] menu entries, one per line, as the reader service lists a site's navigation. */
    fun menu(links: Int): String = (1..links).joinToString("\n") { "*   [Menu $it](https://example.com/menu/$it)" }

    /** Running text of [sentences] * 14 words. */
    fun text(sentences: Int = 10): String = List(sentences) { SENTENCE }.joinToString(" ")

    val articleOnly = "# A title\n\n${text()}"
    val wholePage = "${menu(30)}\n\n# A title\n\n${text()}"

    fun answer(markdown: String): String = "Title: Invented\n\nMarkdown Content:\n$markdown"
}
