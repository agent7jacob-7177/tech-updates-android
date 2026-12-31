package com.code7.techupdates.ui.topics

import androidx.lifecycle.SavedStateHandle
import com.code7.techupdates.data.DefaultTopicPreview
import com.code7.techupdates.data.TopicPreview
import com.code7.techupdates.data.TopicPreviewResult
import com.code7.techupdates.data.TopicSaveResult
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.ui.Routes
import com.code7.techupdates.ui.feed.MainDispatcherRule
import com.code7.techupdates.ui.feed.story
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class EditTopicViewModelTest {
    @get:Rule val main = MainDispatcherRule(StandardTestDispatcher())

    private val topics = inMemoryTopics()
    private val preview = FakeTopicPreview()

    private fun TestScope.viewModel(
        saved: SavedStateHandle = SavedStateHandle(),
        check: TopicPreview = preview,
        settings: TopicSettings = topics,
    ): EditTopicViewModel = EditTopicViewModel(settings, check, saved).also { runCurrent() }

    private fun TestScope.editing(
        id: String,
        saved: SavedStateHandle = SavedStateHandle(),
    ): EditTopicViewModel {
        saved[Routes.ARG_ID] = id
        return viewModel(saved)
    }

    private val EditTopicViewModel.state get() = uiState.value

    private val EditTopicViewModel.answer get() = (state.preview as? TopicCheck.Answered)?.result

    private suspend fun own(): List<FeedTopic> = topics.topics.first().filter { it.builtIn == null }

    private fun EditTopicViewModel.type(
        name: String,
        keywords: String,
    ) {
        onNameChange(name)
        onInputChange(keywords)
    }

    @Test
    fun theKeywords_areCheckedOnceTheyHaveStayedFor600ms() =
        runTest {
            val vm = viewModel()
            vm.onInputChange("kern")
            advanceTimeBy(599)
            vm.onInputChange("kernel")
            advanceTimeBy(599)
            runCurrent()
            assertEquals(emptyList<List<String>>(), preview.asked)

            advanceTimeBy(2)
            runCurrent()

            assertEquals(listOf(listOf("kernel")), preview.asked)
            assertEquals(found(57), vm.answer)
        }

    @Test
    fun makingAChipOfTheTypedText_doesNotCheckAgain() =
        runTest {
            val vm = viewModel()
            vm.onInputChange("Linux")
            advanceUntilIdle()
            vm.commitInput()
            vm.onNameChange("Linux")
            advanceUntilIdle()

            assertEquals(1, preview.asked.size)
            assertEquals(found(57), vm.answer)
        }

    @Test
    fun anAnswerForOlderKeywords_isDropped() =
        runTest {
            preview.held = true
            val vm = viewModel()
            vm.onInputChange("linux")
            advanceUntilIdle()
            assertEquals(TopicCheck.Checking, vm.state.preview)

            vm.onInputChange("kernel")
            advanceUntilIdle()
            preview.pending[0].complete(found(1))
            advanceUntilIdle()
            assertNull(vm.answer)

            // Only now is the newest one asked, or has its answer already been waiting.
            preview.pending.last().complete(found(9))
            advanceUntilIdle()
            assertEquals(found(9), vm.answer)
        }

    @Test
    fun aFailedCheck_saysSo_andSavingStillWorks() =
        runTest {
            preview.result = TopicPreviewResult.Failed
            val vm = viewModel()
            vm.type("Linux", "linux")
            advanceUntilIdle()
            assertEquals(TopicPreviewResult.Failed, vm.answer)

            vm.save()
            advanceUntilIdle()

            assertEquals(listOf("Linux"), own().map { it.name })
        }

    @Test
    fun aCheckThatNeverAnswers_doesNotHoldUpTheSave() =
        runTest {
            preview.held = true
            val vm = viewModel()
            vm.type("Linux", "linux")
            advanceUntilIdle()

            vm.save()
            advanceUntilIdle()

            assertEquals(EditTopicDone(own().single().id), vm.state.done)
            preview.pending.forEach { it.complete(found(0)) }
        }

    @Test
    fun underFiveStories_isLittle_unlessThereAreMoreHits() =
        runTest {
            fun little(result: TopicPreviewResult) = TopicCheck.Answered(result).isLittle

            assertTrue(little(found(0)))
            assertTrue(little(found(4)))
            assertEquals(false, little(found(5)))
            assertEquals(false, little(found(2, more = true)))
            assertEquals(false, little(TopicPreviewResult.Failed))
            assertTrue(little(found(1, fromSites = true)))
        }

    @Test
    fun aComma_andAPasteWithCommasOrLines_makeChips() =
        runTest {
            val vm = viewModel()
            vm.onInputChange("linux,")
            assertEquals(listOf("linux"), vm.state.keywords)
            assertEquals("", vm.state.input)

            vm.onInputChange(" ubuntu , kernel,, Linux\nred  hat")

            assertEquals(listOf("linux", "ubuntu", "kernel", "red hat"), vm.state.keywords)
            assertEquals("", vm.state.input)
        }

    @Test
    fun committing_andRemoving_changeTheChips() =
        runTest {
            val vm = viewModel()
            vm.onInputChange("linux")
            assertEquals(emptyList<String>(), vm.state.keywords)
            vm.commitInput()
            vm.onInputChange("  ")
            vm.commitInput()
            assertEquals(listOf("linux"), vm.state.keywords)

            vm.removeKeyword("linux")

            assertEquals(emptyList<String>(), vm.state.keywords)
        }

    @Test
    fun textLeftInTheField_countsOnSave() =
        runTest {
            val vm = viewModel()
            vm.type("Linux", "linux,")
            vm.onInputChange("kernel")

            vm.save()
            advanceUntilIdle()

            assertEquals(listOf("linux", "kernel"), own().single().keywords)
            assertEquals(EditTopicDone(own().single().id), vm.state.done)
        }

    @Test
    fun emptyFields_areSaidToBeMissingOnlyOnSave() =
        runTest {
            val vm = viewModel()
            assertNull(vm.state.nameError)
            assertNull(vm.state.keywordError)

            vm.save()
            advanceUntilIdle()

            assertEquals(NameError.MISSING, vm.state.nameError)
            assertEquals(KeywordError.MISSING, vm.state.keywordError)
            assertEquals(emptyList<FeedTopic>(), own())
        }

    @Test
    fun theLimits_areSaidAtTheirField_andNothingIsSavedOrAsked() =
        runTest {
            val vm = viewModel()
            vm.onNameChange("n".repeat(25))
            assertEquals(NameError.TOO_LONG, vm.state.nameError)
            vm.onNameChange("n".repeat(24))
            assertNull(vm.state.nameError)

            vm.onInputChange((1..9).joinToString(",") { "w$it" })
            assertEquals(KeywordError.TOO_MANY, vm.state.keywordError)
            vm.removeKeyword("w9")
            assertNull(vm.state.keywordError)

            (1..8).forEach { vm.removeKeyword("w$it") }
            vm.onInputChange("k".repeat(41))
            assertEquals(KeywordError.TOO_LONG, vm.state.keywordError)
            vm.onInputChange((1..5).joinToString(",") { "$it".repeat(40) })
            assertEquals(KeywordError.TOGETHER_TOO_LONG, vm.state.keywordError)

            vm.save()
            advanceUntilIdle()

            assertEquals(emptyList<FeedTopic>(), own())
            assertEquals(emptyList<List<String>>(), preview.asked)
        }

    @Test
    fun aNameInUse_isSaidAtTheName_untilItIsChanged() =
        runTest {
            topics.add("Linux", listOf("linux"))
            val vm = viewModel()
            for (name in listOf("linux", "AI", "ML", "All", "Machine Learning")) {
                vm.type(name, "word")
                vm.save()
                advanceUntilIdle()
                assertEquals(name, NameError.TAKEN, vm.state.nameError)
                assertNull(vm.state.done)
                vm.onNameChange("Kernel")
                assertNull(vm.state.nameError)
            }
            assertEquals(1, own().size)
        }

    @Test
    fun theThirteenthTopic_isRefused() =
        runTest {
            repeat(12) { topics.add("Topic $it", listOf("word")) }
            val vm = viewModel()
            vm.type("One more", "word")

            vm.save()
            advanceUntilIdle()

            assertEquals(SaveError.LIMIT_REACHED, vm.state.saveError)
            assertNull(vm.state.done)
            assertEquals(false, vm.state.saving)
        }

    @Test
    fun aSaveThatCannotBeWritten_isSaid_andCanBeTriedAgain() =
        runTest {
            var broken = true
            val store = topics
            val flaky =
                object : TopicSettings by store {
                    override suspend fun add(
                        name: String,
                        keywords: List<String>,
                    ): TopicSaveResult = if (broken) throw IOException("disk full") else store.add(name, keywords)
                }
            val vm = viewModel(settings = flaky)
            vm.type("Linux", "linux")
            vm.save()
            advanceUntilIdle()
            assertEquals(SaveError.INVALID, vm.state.saveError)
            assertEquals(false, vm.state.saving)

            broken = false
            vm.save()
            advanceUntilIdle()
            assertEquals(own().single().id, vm.state.done?.addedId)
        }

    @Test
    fun whileSaving_theFormDoesNotChange() =
        runTest {
            val vm = viewModel()
            vm.type("Linux", "linux")
            vm.save()
            vm.type("Boats", "boat")
            vm.removeKeyword("linux")
            assertEquals("Linux" to listOf("linux"), vm.state.name to vm.state.keywords)
            assertEquals("", vm.state.input)

            advanceUntilIdle()
            assertEquals(listOf("Linux"), own().map { it.name })
        }

    @Test
    fun aHugePaste_keepsTheSavedStateSmall_andIsStillTooMuch() =
        runTest {
            val saved = SavedStateHandle()
            val vm = viewModel(saved)
            repeat(50) { round -> vm.type("n".repeat(100_000), List(20_000) { "w$round-$it" }.joinToString(",")) }

            val name = saved.get<String>("name").orEmpty()
            val kept = name.length + saved.get<List<String>>("keywords").orEmpty().sumOf { it.length }
            assertTrue("$kept characters", kept < 40_000)
            assertEquals(NameError.TOO_LONG, vm.state.nameError)
            assertEquals(KeywordError.TOO_MANY, vm.state.keywordError)
        }

    @Test
    fun editing_startsFromTheTopic_andKeepsItsId() =
        runTest {
            topics.add("Linux", listOf("linux", "kernel"))
            val id = own().single().id
            val vm = editing(id)
            advanceUntilIdle()
            assertEquals("Linux", vm.state.name)
            assertEquals(listOf("linux", "kernel"), vm.state.keywords)
            assertEquals(false, vm.state.isNew)
            assertEquals(listOf(listOf("linux", "kernel")), preview.asked)

            vm.onNameChange("Penguins")
            vm.save()
            advanceUntilIdle()

            assertEquals(listOf(id to "Penguins"), own().map { it.id to it.name })
            assertEquals(EditTopicDone(null), vm.state.done)
        }

    @Test
    fun editingATopicThatIsDeletedMeanwhile_saysItCouldNotBeSaved() =
        runTest {
            topics.add("Linux", listOf("linux"))
            val id = own().single().id
            val vm = editing(id)
            topics.delete(id)

            vm.save()
            advanceUntilIdle()

            assertEquals(SaveError.INVALID, vm.state.saveError)
        }

    @Test
    fun editingATopicThatIsGone_closes() =
        runTest {
            val vm = editing("own-ffffffff")
            advanceUntilIdle()

            assertEquals(EditTopicDone(null), vm.state.done)
        }

    @Test
    fun whatWasTyped_outlivesTheProcess() =
        runTest {
            val saved = SavedStateHandle()
            val first = viewModel(saved)
            first.type("Linux", "linux,")
            first.onInputChange("ker")

            val restored = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))

            assertEquals("Linux", restored.state.name)
            assertEquals(listOf("linux"), restored.state.keywords)
            assertEquals("ker", restored.state.input)
        }

    @Test
    fun anEditInProgress_outlivesTheProcess_insteadOfTheStoredTopic() =
        runTest {
            topics.add("Linux", listOf("linux"))
            val id = own().single().id
            val saved = SavedStateHandle()
            editing(id, saved).also { advanceUntilIdle() }.onNameChange("Penguins")

            val restored = editing(id, SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
            advanceUntilIdle()

            assertEquals("Penguins", restored.state.name)
            assertEquals(listOf("linux"), restored.state.keywords)
        }

    /** The privacy text: while Hacker News is off, the keywords stay on the device, also when saving. */
    @Test
    fun withHackerNewsOff_nothingIsSent_andTheSitesAreCounted() =
        runTest {
            val sent = mutableListOf<String>()
            val engine =
                MockEngine { request ->
                    sent += request.url.toString()
                    respond("")
                }
            val now = 1_000_000L
            val site = story("f:x:1", "A new kernel for old laptops").copy(createdAtEpochSec = now - 60)
            val check = DefaultTopicPreview(HnApi(engine), { listOf(site) }, { false }, { now })
            val vm = viewModel(check = check)

            vm.type("Kernels", "kernel")
            advanceUntilIdle()
            val found = vm.answer as TopicPreviewResult.Found
            vm.save()
            advanceUntilIdle()

            assertEquals(1, found.count)
            assertTrue(found.fromSites)
            assertEquals(emptyList<String>(), sent)
        }
}
