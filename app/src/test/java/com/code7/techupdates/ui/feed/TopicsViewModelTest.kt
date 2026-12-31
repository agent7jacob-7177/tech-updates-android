package com.code7.techupdates.ui.feed

import com.code7.techupdates.data.Page
import com.code7.techupdates.ui.comments.CommentsViewModel
import com.code7.techupdates.ui.comments.FakeDiscussions
import com.code7.techupdates.ui.comments.FakeModeration
import com.code7.techupdates.ui.library.FakeLibrarySource
import com.code7.techupdates.ui.library.LibraryViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The feed with the user's topics (docs/TOPICS_PLAN.md, rules 6, 7 and 9), and the tags of the other lists. */
@OptIn(ExperimentalCoroutinesApi::class)
class TopicsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val stores = TopicStores()
    private val robot = story("1", "A robot learns to fold towels for AI labs")
    private val chip = story("2", "A new chip for old laptops")
    private val source =
        FakeFeedSource().apply {
            responses[0] = Result.success(Page(listOf(robot, chip), 0, 1, fetchedAtEpochSec = 500L))
        }

    private fun TestScope.viewModel(): FeedViewModel {
        val vm =
            FeedViewModel(
                source,
                FakeLibrary(),
                FakeLearner(),
                stores.settings,
                nowEpochSec = { 2_000L },
                topicSettings = stores.topics,
            )
        vm.uiState.launchIn(backgroundScope)
        runCurrent()
        return vm
    }

    private val FeedViewModel.tags
        get() = (uiState.value.content as FeedContent.Stories).cards.map { it.topic?.id }

    private suspend fun addRobotics() {
        stores.topics.add("Robotics", listOf("robot"))
    }

    @Test
    fun anOwnTopic_isAskedForWithItsKeywords_andTagged() =
        runTest {
            addRobotics()
            val vm = viewModel()
            vm.selectTopic(Robotics.id)
            runCurrent()

            assertEquals(Robotics.id, vm.uiState.value.topicId)
            assertEquals(Robotics, source.lastQuery.ownTopic)
            assertEquals(Robotics.id, source.lastQuery.topicId)
        }

    @Test
    fun theTag_isTheFirstShownTopicInTheUsersOrder() =
        runTest {
            addRobotics()
            val vm = viewModel()
            // "AI" is before the own topic.
            assertEquals(listOf("AI", "Hardware"), vm.tags)
            val asked = source.requests.size

            stores.topics.move(Robotics.id, 0)
            runCurrent()

            assertEquals(listOf(Robotics.id, "Hardware"), vm.tags)
            assertEquals(
                Robotics.id,
                vm.uiState.value.topics!!
                    .first()
                    .id,
            )
            // A new order does not load the list again.
            assertEquals(asked, source.requests.size)
        }

    @Test
    fun aHiddenTopic_givesNoTag() =
        runTest {
            val vm = viewModel()
            stores.topics.setVisible("Hardware", false)
            runCurrent()

            assertEquals(listOf("AI", null), vm.tags)
        }

    @Test
    fun hidingTheSelectedTopic_goesBackToAll() =
        runTest {
            val vm = viewModel()
            vm.selectTopic("Hardware")
            runCurrent()

            stores.topics.setVisible("Hardware", false)
            runCurrent()

            assertEquals("", vm.uiState.value.topicId)
            assertEquals("", source.lastQuery.topicId)
            vm.selectTopic("Hardware")
            assertEquals("a hidden topic cannot be chosen", "", vm.uiState.value.topicId)
        }

    @Test
    fun deletingTheSelectedTopic_goesBackToAll() =
        runTest {
            addRobotics()
            val vm = viewModel()
            vm.selectTopic(Robotics.id)
            runCurrent()

            stores.topics.delete(Robotics.id)
            runCurrent()

            assertEquals("", vm.uiState.value.topicId)
            assertEquals("", source.lastQuery.topicId)
            assertNull(source.lastQuery.ownTopic)
        }

    @Test
    fun editingTheSelectedTopic_loadsItsListAgain() =
        runTest {
            addRobotics()
            val vm = viewModel()
            vm.selectTopic(Robotics.id)
            runCurrent()
            val asked = source.requests.size

            stores.topics.update(Robotics.id, "Robotics", listOf("robot", "drone"))
            runCurrent()

            assertEquals(asked + 1, source.requests.size)
            assertEquals(listOf("robot", "drone"), source.lastQuery.ownTopic?.keywords)
        }

    @Test
    fun aRestart_keepsTheOwnTopic() =
        runTest {
            addRobotics()
            viewModel().selectTopic(Robotics.id)
            runCurrent()
            source.requests.clear()

            val restarted = viewModel()

            assertEquals(Robotics.id, restarted.uiState.value.topicId)
            assertEquals(
                Robotics,
                source.requests
                    .first()
                    .first.ownTopic,
            )
        }

    @Test
    fun aTopicJustAdded_isSelectedOnceItIsKnownHere() =
        runTest {
            val vm = viewModel()
            // Asked for before the list has it: a plain selectTopic would be ignored.
            vm.selectWhenKnown(Robotics.id)
            runCurrent()
            assertEquals("", vm.uiState.value.topicId)

            addRobotics()
            runCurrent()

            assertEquals(Robotics.id, vm.uiState.value.topicId)
            assertEquals(Robotics, source.lastQuery.ownTopic)
        }

    @Test
    fun emptyPagesWithMoreLeft_offerMore_andGoOnAfterTheLastOneAsked() =
        runTest {
            addRobotics()
            stores.settings.setSelectedTopic(Robotics.id)
            // Three pages had nothing that matched: the answer is the third one, empty.
            source.responses[0] = Result.success(Page(emptyList(), page = 2, nbPages = 5, fetchedAtEpochSec = 500L))
            source.responses[3] = Result.success(Page(listOf(robot), page = 3, nbPages = 5, fetchedAtEpochSec = 500L))
            val vm = viewModel()

            val empty = vm.uiState.value.content as FeedContent.Stories
            assertTrue(empty.isEmpty)
            assertTrue(empty.canLoadMore)
            vm.loadMore()
            runCurrent()

            assertEquals(3, source.lastQuery.page)
            assertEquals(listOf("AI"), vm.tags)
        }

    @Test
    fun libraryTags_leaveOutHiddenTopics() =
        runTest {
            val library = FakeLibrarySource().apply { save(chip) }
            val vm = LibraryViewModel(library, source, FakeLearner(), { 2_000L }, topicSettings = stores.topics)
            vm.uiState.launchIn(backgroundScope)
            runCurrent()
            assertEquals(
                "Hardware",
                vm.uiState.value.cards
                    .single()
                    .topic
                    ?.id,
            )

            stores.topics.setVisible("Hardware", false)
            runCurrent()

            assertNull(
                vm.uiState.value.cards
                    .single()
                    .topic,
            )
        }

    @Test
    fun theDiscussionsState_hasTheUsersTopics() =
        runTest {
            stores.topics.setVisible("Hardware", false)
            val vm = CommentsViewModel("1", FakeDiscussions(), FakeModeration(), topicSettings = stores.topics)
            runCurrent()

            assertEquals(stores.topics.topics.first(), vm.uiState.value.topics)
        }
}
