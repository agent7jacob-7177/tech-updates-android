package com.code7.techupdates.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class HeroImageParserTest {
    private val page = "https://example.com/blog/post"

    private fun parse(
        head: String,
        url: String = page,
    ) = HeroImageParser.parse("<html><head>$head</head>", url)

    @Test
    fun ogImage_allNamesAndAttributes() {
        val img = "https://cdn.example.com/a.png"
        assertEquals(img, parse("""<meta property="og:image" content="$img">"""))
        assertEquals(img, parse("""<meta property="og:image:url" content="$img">"""))
        assertEquals(img, parse("""<meta property="og:image:secure_url" content="$img">"""))
        assertEquals(img, parse("""<meta name="og:image" content="$img">"""))
        assertEquals(img, parse("""<meta name="twitter:image" content="$img">"""))
        assertEquals(img, parse("""<meta name="twitter:image:src" content="$img">"""))
        assertEquals(img, parse("""<meta property="twitter:image" content="$img">"""))
    }

    @Test
    fun attributeOrder_quotesAndCase() {
        val img = "https://cdn.example.com/a.png"
        assertEquals(img, parse("""<meta content="$img" property="og:image">"""))
        assertEquals(img, parse("""<meta content='$img' property='og:image'>"""))
        assertEquals(img, parse("""<meta content=$img property=og:image>"""))
        assertEquals(img, parse("""<META PROPERTY="OG:IMAGE" CONTENT="$img" />"""))
        assertEquals(img, parse("""<meta content=$img property=og:image/>"""))
        assertEquals(img, parse("<meta\n  property = \"og:image\"\n  content = \"$img\"\n/>"))
        assertEquals(img, parse("""<meta data-x="a>b" property="og:image" content="$img">"""))
    }

    @Test
    fun ogFamilyBeatsTwitter_whateverTheOrder() {
        val og = "https://cdn.example.com/og.png"
        val tw = "https://cdn.example.com/tw.png"
        assertEquals(og, parse("""<meta name="twitter:image" content="$tw"><meta property="og:image" content="$og">"""))
        assertEquals(tw, parse("""<meta name="twitter:image" content="$tw"><meta name="description" content="x">"""))
    }

    @Test
    fun emptyOgValue_fallsBackToTwitter() {
        val tw = "https://cdn.example.com/tw.png"
        assertEquals(tw, parse("""<meta property="og:image" content=""><meta name="twitter:image" content="$tw">"""))
    }

    @Test
    fun noImage_orNoContent() {
        assertNull(parse("""<meta property="og:title" content="x">"""))
        assertNull(parse("""<meta property="og:image">"""))
        assertNull(parse("<!-- <meta property=\"og:image\" content=\"https://a.example/x.png\"> -->"))
    }

    @Test
    fun htmlEntities_areUnescaped() {
        assertEquals(
            "https://cdn.example.com/a.png?x=1&y=2",
            parse("""<meta property="og:image" content="https://cdn.example.com/a.png?x=1&amp;y=2">"""),
        )
        assertEquals(
            "https://cdn.example.com/a.png?x=1&y=2",
            parse("""<meta property="og:image" content="https://cdn.example.com/a.png?x=1&#38;y=2">"""),
        )
        assertEquals(
            "https://cdn.example.com/a.png?x=1&y=2",
            parse("""<meta property="og:image" content="https://cdn.example.com/a.png?x=1&#x26;y=2">"""),
        )
        assertEquals("a&b<>\"'&nope;", HeroImageParser.unescape("a&amp;b&lt;&gt;&quot;&apos;&nope;"))
        assertEquals("&#0;&#xD800;", HeroImageParser.unescape("&#0;&#xD800;"))
    }

    @Test
    fun relativeUrls_resolveAgainstFinalPageUrl() {
        fun og(value: String) = parse("""<meta property="og:image" content="$value">""")
        assertEquals("https://example.com/img/a.png", og("/img/a.png"))
        assertEquals("https://example.com/blog/img/a.png", og("img/a.png"))
        assertEquals("https://example.com/img/a.png", og("../img/a.png"))
        assertEquals("https://cdn.example.net/a.png", og("//cdn.example.net/a.png"))
        assertEquals("https://example.com/blog/a.png?v=2", og("a.png?v=2"))
    }

    @Test
    fun httpImage_isUpgradedToHttps() {
        assertEquals(
            "https://cdn.example.com/a.png",
            parse("""<meta property="og:image" content="http://cdn.example.com/a.png">"""),
        )
        assertEquals(
            "https://cdn.example.com/a.png",
            parse("""<meta property="og:image" content="HTTP://cdn.example.com/a.png">"""),
        )
    }

    @Test
    fun otherSchemes_dataUris_spacesAndBrackets_areNone() {
        fun og(value: String) = parse("""<meta property="og:image" content="$value">""")
        assertNull(og("data:image/png;base64,iVBORw0KGgo="))
        assertNull(og("javascript:alert(1)"))
        assertNull(og("ftp://example.com/a.png"))
        assertNull(og("file:///etc/a.png"))
        assertNull(og("[object Object]"))
        assertNull(og("https://example.com/a[1].png"))
        assertNull(og("https://example.com/a b.png"))
    }

    @Test
    fun svg_isNone() {
        assertNull(parse("""<meta property="og:image" content="https://example.com/logo.svg">"""))
        assertNull(parse("""<meta property="og:image" content="https://example.com/LOGO.SVG?v=1">"""))
        assertEquals(
            "https://example.com/a.png?f=x.svg",
            parse("""<meta property="og:image" content="https://example.com/a.png?f=x.svg">"""),
        )
    }

    @Test
    fun genericPictures_areNone() {
        listOf(
            "https://static.arxiv.org/static/browse/0.3.4/images/arxiv-logo-fb.png",
            "https://arxiv.org/static/base/1.0.0a5/images/arxiv-logo-one-color-white.svg.png",
            "https://bearblog.dev/static/og-image.png",
            "https://claude.ai/images/claude_ogimage.png",
            "https://www.w3.org/assets/website-2021/images/w3c-opengraph-image.png",
        ).forEach {
            assertNull(parse("""<meta property="og:image" content="$it">"""), it)
            assertTrue(GenericHeroImages.isGeneric(it), it)
        }
        assertNull(parse("""<meta property="og:image" content="http://claude.ai/images/claude_ogimage.png?x=1">"""))
    }

    @Test
    fun otherPicturesOnTheSameSites_areFine() {
        listOf(
            "https://arxiv.org/abs/2401.00001.png",
            "https://bearblog.dev/static/other.png",
            "https://claude.ai/images/other.png",
            "https://notarxiv.org/static/a.png",
            "https://example.com/static/og-image.png",
        ).forEach { assertFalse(GenericHeroImages.isGeneric(it), it) }
    }

    @Test
    fun unusableValue_fallsThroughToTheNextTag() {
        val img = "https://cdn.example.com/a.png"
        assertEquals(
            img,
            parse("""<meta property="og:image" content="[object Object]"><meta name="twitter:image" content="$img">"""),
        )
        assertEquals(
            img,
            parse("""<meta property="og:image" content="/logo.svg"><meta property="og:image" content="$img">"""),
        )
    }

    @Test
    fun commentedOutTags_areIgnored() {
        val img = "https://cdn.example.com/a.png"
        val tag = """<meta property="og:image" content="$img">"""
        assertNull(parse("<!-- $tag -->"))
        assertNull(parse("<!-- never closed $tag"))
        assertEquals(img, parse("<!-- a --> $tag <!-- b -->"))
    }

    /** These overflowed the stack or ran for minutes when the tags were matched with regular expressions. */
    @Test
    fun hugeMalformedPages_areScannedQuickly() {
        val pages =
            listOf(
                "<meta " + "a ".repeat(HUGE / 2) + ">",
                "<meta content=\"" + "x".repeat(HUGE),
                "<meta " + "x".repeat(HUGE),
                "<meta \"".repeat(HUGE / 7),
                "<meta a='".repeat(HUGE / 9),
                "<!--".repeat(HUGE / 4),
                "<".repeat(HUGE),
            )
        val elapsed = measureTime { pages.forEach { assertNull(HeroImageParser.parse(it, page)) } }
        assertTrue(elapsed < 10.seconds, "took $elapsed")
    }

    private companion object {
        const val HUGE = 512 * 1024
    }
}
