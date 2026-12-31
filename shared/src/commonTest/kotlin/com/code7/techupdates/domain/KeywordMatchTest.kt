package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class KeywordMatchTest {
    private fun hit(
        keyword: String,
        title: String,
    ) = assertTrue(KeywordMatch.matches(title, keyword), "$keyword should be in: $title")

    private fun miss(
        keyword: String,
        title: String,
    ) = assertFalse(KeywordMatch.matches(title, keyword), "$keyword should not be in: $title")

    @Test
    fun wholeWordsOnly() {
        hit("ev", "A new EV is out")
        hit("ev", "Used EVs get cheaper")
        miss("ev", "Email for everyone")
        miss("ev", "The dev diary")
        miss("ev", "EV2 announced")
    }

    @Test
    fun pluralWithSOrEs() {
        hit("robot", "Robots at work")
        hit("box", "Two boxes")
        hit("Robot", "a ROBOT arm")
        miss("robot", "Robotics lab")
        miss("robots", "One robot")
    }

    @Test
    fun punctuationInTheKeyword() {
        hit("c++", "Modern C++ tricks")
        hit("c++", "Why C++?")
        miss("c++", "C is enough")
        hit("c#", "What is new in C#")
        hit(".net", "Moving to .NET")
        hit("node.js", "Node.js 30 released")
        miss("node.js", "A nodexjs thing")
    }

    @Test
    fun punctuationAtTheEdges() {
        hit("rust", "(Rust) in the kernel")
        hit("rust", "Written in Rust.")
        hit("rust", "rust: a tour")
        hit("rust", "Go-to-Rust rewrite")
        hit("rust", "rust")
    }

    @Test
    fun phrasesAndRunsOfSpace() {
        hit("machine learning", "Machine   Learning at home")
        hit("machine  learning", "On machine\tlearning")
        hit("self driving car", "Self driving cars")
        miss("machine learning", "Machine-made learning")
        miss("machine learning", "Washing machine, learning curve")
        miss("", "anything")
    }

    @Test
    fun scriptsWithoutSpacesMatchAnywhere() {
        hit("芯片", "国产芯片发布")
        hit("ロボット", "新型ロボットの話")
        hit("หุ่นยนต์", "ข่าวหุ่นยนต์ใหม่")
        miss("芯片", "国产软件发布")
    }

    @Test
    fun accents() {
        hit("café", "The CAFÉ protocol")
        hit("zürich", "Meet in Zürich")
        miss("caf", "The café protocol")
        miss("cafe", "The café protocol")
    }

    @Test
    fun aVeryLongTitleIsQuick() {
        val title = "everyone ".repeat(12_000) + "a".repeat(92_000)
        val keywords = listOf("ev", "a".repeat(39) + "b", "aaaa", "c++", "zzz")
        val time = measureTime { assertFalse(KeywordMatch.matchesAny(title, keywords)) }
        assertTrue(time < 5.seconds, "took $time")
        assertTrue(KeywordMatch.matchesAny("$title ev", keywords))
    }
}
