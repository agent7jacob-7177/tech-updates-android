package com.code7.techupdates.ui.reader

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class TagGuardFixtureTest {
    @Test
    fun theReaderFixturesStayByteForByte() {
        listOf("article.txt", "empty.txt").forEach { name ->
            val bytes = checkNotNull(javaClass.getResourceAsStream("/reader/$name")) { name }.use { it.readBytes() }
            assertArrayEquals(name, bytes, guardLongTags(bytes.decodeToString()).encodeToByteArray())
        }
    }
}
