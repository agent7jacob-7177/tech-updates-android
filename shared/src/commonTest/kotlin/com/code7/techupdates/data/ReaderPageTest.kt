package com.code7.techupdates.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** Made-up answers of the reader service. */
class ReaderPageTest {
    private val sentence = "The made-up workshop finished its wooden bicycle after many quiet evenings. "
    private val article = "# Wooden bicycle\n\n" + List(8) { sentence + sentence }.joinToString("\n\n")

    private fun answer(
        markdown: String,
        warning: String = "",
    ): PageAnswer {
        val header = "Title: Example\n\nURL Source: https://example.com/a\n\n$warning"
        return ReaderPage.read("$header\n\nMarkdown Content:\n$markdown")
    }

    @Test
    fun anArticleIsText() {
        assertEquals(PageAnswer.TEXT, answer(article))
        assertEquals(PageAnswer.TEXT, ReaderPage.read(article))
    }

    @Test
    fun linksAndPicturesInAnArticleDoNotHideItsText() {
        val line = "We read [the plan](https://example.com/p) and ![a chart](https://example.com/c.png) " + sentence
        assertEquals(PageAnswer.TEXT, answer(List(6) { line }.joinToString("\n\n")))
    }

    @Test
    fun aTargetThatRefusedIsNoText() {
        listOf("401: Unauthorized", "403: Forbidden", "451: Unavailable").forEach {
            assertEquals(PageAnswer.NO_TEXT, answer(article, "Warning: Target URL returned error $it"))
        }
        val captcha = "Warning: This page maybe requiring CAPTCHA, please make sure you are authorized."
        assertEquals(PageAnswer.NO_TEXT, answer("", captcha))
    }

    @Test
    fun aMissingPageOrABrokenSiteSaysNothing() {
        listOf("404: Not Found", "429: Too Many Requests", "500: Server Error").forEach {
            assertEquals(PageAnswer.NO_ANSWER, answer("Sorry.", "Warning: Target URL returned error $it"))
        }
    }

    @Test
    fun aBotCheckIsNoText() {
        val page =
            "## Just a moment...\n\nPlease verify you are human by completing the action below.\n\n" +
                "example.com needs to review the security of your connection before proceeding."
        assertEquals(PageAnswer.NO_TEXT, answer(page))
        assertEquals(PageAnswer.NO_TEXT, answer(page, "Warning: Target URL returned error 503: Unavailable"))
        val padded = page + "\n\n$sentence".repeat(5)
        assertEquals(PageAnswer.NO_TEXT, answer(padded))
    }

    @Test
    fun aLongConsentWallIsNoText() {
        val wall =
            "# We value your privacy\n\n" +
                List(30) { "We and our 900 partners store cookies and process personal data such as identifiers." }
                    .joinToString("\n\n") +
                "\n\nAccept all\n\nReject all"
        assertEquals(PageAnswer.NO_TEXT, answer(wall))
    }

    @Test
    fun anArticleUnderACookieBannerIsText() {
        assertEquals(PageAnswer.TEXT, answer("We use cookies to improve this site. Accept all\n\n$article"))
    }

    @Test
    fun aLongArticleAboutBotChecksIsText() {
        val line = "Why does every page ask whether you are a robot? " + sentence
        assertEquals(PageAnswer.TEXT, answer(List(30) { line }.joinToString("\n\n")))
    }

    @Test
    fun almostNoTextIsNoText() {
        assertEquals(PageAnswer.NO_TEXT, answer(""))
        assertEquals(PageAnswer.NO_TEXT, answer("# A headline\n\n$sentence"))
    }

    @Test
    fun aShortPostSaysNothing() {
        assertEquals(PageAnswer.NO_ANSWER, answer("# A short post\n\n$sentence\n\n$sentence"))
    }

    @Test
    fun menusAndPicturesAreNotText() {
        val menu = "*   [A long entry of the menu that leads somewhere else](https://example.com/section)"
        val picture = "[![Image: a long description of a logo](https://example.com/logo.png)](https://example.com/home)"
        assertEquals(PageAnswer.NO_TEXT, answer(List(40) { "$menu\n$picture" }.joinToString("\n")))
    }

    @Test
    fun unclosedBracketsDoNotHang() {
        assertEquals(PageAnswer.TEXT, answer("[".repeat(100_000) + "](".repeat(20_000) + "![".repeat(20_000)))
    }
}
