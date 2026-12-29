package com.code7.techupdates.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

/** The copy of a list's order that a reader gets ([readingOrder], [ReadingOrders]). */
class ReadingOrderTest {
    private fun listed(vararg ids: String) = ids.map { ListedStory(it) }

    @Test
    fun theOrderIsTheLists() {
        assertEquals(listOf("3", "1", "2"), readingOrder(listed("3", "1", "2"), "1"))
    }

    @Test
    fun storiesThatOpenOnTheirSite_areSkipped() {
        val list = listOf(ListedStory("1"), ListedStory("site", opensInReader = false), ListedStory("2"))
        assertEquals(listOf("1", "2"), readingOrder(list, "1"))
    }

    @Test
    fun atMostFiftyBeforeAndAfter() {
        val list = List(200) { ListedStory("$it") }
        assertEquals(List(101) { "${it + 50}" }, readingOrder(list, "100"))
        assertEquals(List(53) { "$it" }, readingOrder(list, "2"))
        assertEquals(List(51) { "${it + 149}" }, readingOrder(list, "199"))
    }

    /** The skipped ones do not use up places. */
    @Test
    fun fiftyAreCountedWithoutTheSkippedOnes() {
        val list = List(200) { ListedStory("$it", opensInReader = it % 2 == 0) }
        assertEquals(List(51) { "${it * 2}" }, readingOrder(list, "0"))
    }

    @Test
    fun noOrder_outsideTheList() {
        assertEquals(emptyList<String>(), readingOrder(listed("1", "2"), "9"))
        assertEquals(emptyList<String>(), readingOrder(emptyList(), "1"))
    }

    /** Nothing to swipe to, but the reader can tell that a list opened it. */
    @Test
    fun aStoryWithoutAnother_isAnOrderOfOne() {
        assertEquals(listOf("1"), readingOrder(listed("1"), "1"))
        assertEquals(listOf("1"), readingOrder(listOf(ListedStory("1"), ListedStory("2", false)), "1"))
    }

    @Test
    fun eachListHasItsOwnOrder_andACopyDoesNotFollowIt() {
        val orders = ReadingOrders()
        orders.report("news", listed("1", "2", "3"))
        orders.report("library", listed("3", "1"))
        val copy = orders.around("news", "1")
        assertEquals(listOf("3", "1"), orders.around("library", "1"))

        orders.report("news", listed("2", "3", "4"))
        assertEquals(listOf("1", "2", "3"), copy)
        assertEquals(listOf("2", "3", "4"), orders.around("news", "2"))
        assertEquals(emptyList<String>(), orders.around("news", "1"))
        assertEquals(emptyList<String>(), orders.around(null, "2"))
        assertEquals(emptyList<String>(), orders.around("foryou", "2"))
    }
}
