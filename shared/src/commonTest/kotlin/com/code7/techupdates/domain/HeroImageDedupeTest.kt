package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class HeroImageDedupeTest {
    private val hero = "https://cdn.example.com/img/a.jpg"

    @Test
    fun dropsAFirstImageThatIsTheHero() {
        assertEquals("Body text.", dropLeadingImage("![](https://cdn.example.com/img/a.jpg)\n\nBody text.", hero))
    }

    @Test
    fun ignoresSchemeQueryAndFragment() {
        val md = "![Alt text](http://cdn.example.com/img/a.jpg?w=800&q=80#top \"Title\")\n\nBody"
        assertEquals("Body", dropLeadingImage(md, hero))
        assertEquals(
            "Body",
            dropLeadingImage("![](//cdn.example.com/img/a.jpg)\n\nBody", "https://cdn.example.com/img/a.jpg?x=1"),
        )
    }

    @Test
    fun hostIsCaseInsensitiveButPathIsNot() {
        assertEquals("Body", dropLeadingImage("![](https://CDN.example.com/img/a.jpg)\n\nBody", hero))
        val other = "![](https://cdn.example.com/img/A.jpg)\n\nBody"
        assertEquals(other, dropLeadingImage(other, hero))
    }

    @Test
    fun skipsLeadingBlankLines() {
        assertEquals("Body", dropLeadingImage("\n \n![](https://cdn.example.com/img/a.jpg)\nBody", hero))
    }

    @Test
    fun dropsALinkedImage() {
        val md = "[![x](https://cdn.example.com/img/a.jpg)](https://example.com/story)\n\nBody"
        assertEquals("Body", dropLeadingImage(md, hero))
    }

    @Test
    fun keepsTextThatFollowsOnTheSameLine() {
        assertEquals(
            "Caption here\n\nBody",
            dropLeadingImage("![](https://cdn.example.com/img/a.jpg) Caption here\n\nBody", hero),
        )
    }

    @Test
    fun keepsADifferentFirstImage() {
        val md = "![](https://cdn.example.com/img/b.jpg)\n\nBody\n\n![](https://cdn.example.com/img/a.jpg)"
        assertEquals(md, dropLeadingImage(md, hero))
    }

    @Test
    fun keepsTheHeroPictureWhenBodyTextComesFirst() {
        val md = "Intro.\n\n![](https://cdn.example.com/img/a.jpg)\n\nBody"
        assertEquals(md, dropLeadingImage(md, hero))
        val heading = "# Title\n\n![](https://cdn.example.com/img/a.jpg)"
        assertEquals(heading, dropLeadingImage(heading, hero))
    }

    @Test
    fun onlyTheFirstOfTwoEqualImagesGoes() {
        val md = "![](https://cdn.example.com/img/a.jpg)\n\n![](https://cdn.example.com/img/a.jpg)\n\nBody"
        assertEquals("![](https://cdn.example.com/img/a.jpg)\n\nBody", dropLeadingImage(md, hero))
    }

    @Test
    fun textWithoutImagesIsUnchanged() {
        assertEquals("", dropLeadingImage("", hero))
        assertEquals("Just text.", dropLeadingImage("Just text.", hero))
    }
}
