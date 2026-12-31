package com.code7.techupdates.ui.foryou

import androidx.lifecycle.SavedStateHandle
import com.code7.techupdates.data.FakeFeedStories
import com.code7.techupdates.domain.SearchRequest
import com.code7.techupdates.ui.feed.FakeLibrary
import com.code7.techupdates.ui.feed.MainDispatcherRule
import com.code7.techupdates.ui.feed.Robotics
import com.code7.techupdates.ui.feed.TopicStores
import com.code7.techupdates.ui.feed.story
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** "For you" with the user's topics: the chip filter, the fall back to "All" and the tags. */
@OptIn(ExperimentalCoroutinesApi::class)
class ForYouTopicsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val stores = TopicStores()
    private val savedState = SavedStateHandle()
    private val source =
        FakeCandidates(
            listOf(
                story("robot", "A robot learns to fold towels", points = 90),
                story("chip", "A new chip for old laptops", points = 40),
            ),
        )

    private fun TestScope.browse(state: SavedStateHandle = savedState): ForYouBrowseViewModel {
        val vm = ForYouBrowseViewModel(FakeLibrary(), FakeLearnerData(), state, topicSettings = stores.topics)
        runCurrent()
        return vm
    }

    private val sites = FakeFeedStories()

    private fun TestScope.content(filter: ForYouFilter): ForYouContent {
        val vm =
            ForYouViewModel(
                source,
                FakeLibrary(),
                FakeLearnerData(),
                { 2_000L },
                main.dispatcher,
                feedStories = sites,
                topicSettings = stores.topics,
            )
        vm.uiState.launchIn(backgroundScope)
        vm.show(filter)
        runCurrent()
        return vm.uiState.value.content
    }

    private fun TestScope.picks(filter: ForYouFilter): List<Pair<String, String?>> =
        (content(filter) as ForYouContent.Picks).cards.map { it.story.id to it.topic?.id }

    private val roboticsOnly = ForYouFilter(topicId = Robotics.id, ownTopic = Robotics)

    private val SearchRequest.isForOwnTopic get() = "optionalWords" in params

    private suspend fun addRobotics() {
        stores.topics.add("Robotics", listOf("robot"))
    }

    @Test
    fun aTopicJustAdded_isSelectedOnceItIsKnownHere() =
        runTest {
            val vm = browse()
            vm.selectWhenKnown(Robotics.id)
            runCurrent()
            assertEquals("", vm.uiState.value.filter.topicId)

            addRobotics()
            runCurrent()

            assertEquals(Robotics.id, vm.uiState.value.filter.topicId)
        }

    @Test
    fun anOwnTopic_narrowsThePicks_andTagsThem() =
        runTest {
            addRobotics()
            val vm = browse()
            vm.selectTopic(Robotics.id)
            runCurrent()

            assertEquals(Robotics, vm.uiState.value.filter.ownTopic)
            assertEquals(listOf("robot" to Robotics.id), picks(vm.uiState.value.filter))
        }

    @Test
    fun anOwnTopic_isSearchedFor_andOnlyThen() =
        runTest {
            addRobotics()
            picks(ForYouFilter(topicId = Robotics.id, ownTopic = Robotics))
            val own = source.requests.filter { "optionalWords" in it.params }
            assertEquals(listOf("robot robots"), own.map { it.params["query"] })

            source.requests.clear()
            picks(ForYouFilter(topicId = "AI"))
            assertEquals(emptyList<String>(), source.requests.mapNotNull { it.params["optionalWords"] })
        }

    @Test
    fun aStoryOnlyTheTopicsOwnSearchFinds_isListed() =
        runTest {
            addRobotics()
            source.answer =
                { if (it.isForOwnTopic) listOf(story("found", "Robots at work")) else source.stories.drop(1) }

            assertEquals(listOf("found" to Robotics.id), picks(roboticsOnly))
            assertEquals("100", source.requests.single { it.isForOwnTopic }.params["hitsPerPage"])
        }

    @Test
    fun whenTheTopicsSearchFails_andNothingElseMatches_itIsAnError() =
        runTest {
            addRobotics()
            source.failing = { it.isForOwnTopic }
            assertEquals(listOf("robot" to Robotics.id), picks(roboticsOnly))

            source.stories = source.stories.drop(1)
            assertEquals(ForYouContent.Error, content(roboticsOnly))
        }

    @Test
    fun aHackerNewsStoryOffTheTopic_doesNotHideTheSitesStoryAtItsAddress() =
        runTest {
            addRobotics()
            val address = "https://www.example.com/arm"
            source.stories = listOf(story("hn", "It folds towels", url = address))
            sites.stories.value =
                listOf(story("f:lwn:1", "A robot folds towels", url = address).copy(sourceId = "lwn"))

            assertEquals(listOf("f:lwn:1" to Robotics.id), picks(roboticsOnly))
        }

    @Test
    fun aHiddenTopic_givesNoTag() =
        runTest {
            stores.topics.setVisible("Hardware", false)

            assertEquals(listOf("robot" to null, "chip" to null), picks(ForYouFilter()))
        }

    @Test
    fun hidingOrDeletingTheSelectedTopic_goesBackToAll() =
        runTest {
            addRobotics()
            val vm = browse()
            vm.selectTopic("Hardware")
            runCurrent()
            stores.topics.setVisible("Hardware", false)
            runCurrent()
            assertEquals(ForYouFilter(), vm.uiState.value.filter)

            vm.selectTopic(Robotics.id)
            runCurrent()
            stores.topics.delete(Robotics.id)
            runCurrent()
            assertEquals(ForYouFilter(), vm.uiState.value.filter)

            // Shown again, it does not come back by itself.
            stores.topics.setVisible("Hardware", true)
            runCurrent()
            assertEquals("", vm.uiState.value.filter.topicId)
        }

    @Test
    fun aRestoredScreen_keepsTheOwnTopic() =
        runTest {
            addRobotics()
            browse().selectTopic(Robotics.id)
            runCurrent()

            val restored = browse()

            assertEquals(Robotics, restored.uiState.value.filter.ownTopic)
        }
}
