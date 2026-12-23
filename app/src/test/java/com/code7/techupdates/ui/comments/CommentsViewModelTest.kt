package com.code7.techupdates.ui.comments

import app.cash.turbine.test
import com.code7.techupdates.data.Discussion
import com.code7.techupdates.domain.Comment
import com.code7.techupdates.domain.CommentMask
import com.code7.techupdates.domain.ReportDraft
import com.code7.techupdates.domain.Story
import com.code7.techupdates.ui.feed.MainDispatcherRule
import com.code7.techupdates.ui.feed.story
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class CommentsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val source = FakeDiscussions()
    private val moderation = FakeModeration()

    private fun c(
        id: Long,
        text: String? = "c$id",
        vararg kids: Comment,
    ) = Comment(id, "u$id", text, 500, kids.toList())

    private var now = 2_000_000L

    // 1 -> 2 -> 3, and 4
    private val comments = listOf(c(1, "one", c(2, "two", c(3))), c(4))
    private val fresh = story("1", title = "Fresh title", points = 99)

    private fun viewModel() = CommentsViewModel("1", source, moderation, nowMillis = { now })

    private val CommentsUiState.ready get() = content as CommentsContent.Ready

    private fun CommentsContent.ids() = (this as CommentsContent.Ready).rows.map { it.id }

    @Test
    fun loading_showsCachedStoryHeader() =
        runTest {
            source.cached["1"] = story("1")
            source.gate = CompletableDeferred()
            val vm = viewModel()
            vm.uiState.test {
                val state = awaitItem()
                assertEquals(CommentsContent.Loading, state.content)
                assertEquals("Story 1", state.story?.title)
                assertEquals("example.com", state.domain)
                assertEquals("https://news.ycombinator.com/item?id=1", state.hnUrl)
                assertEquals(2_000L, state.nowEpochSec)
                source.gate?.complete(Unit)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun loaded_showsThreadWithDeeperRepliesCollapsed() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            val state = vm.uiState.value
            assertEquals("Fresh title", state.story?.title)
            assertEquals(4, state.ready.total)
            assertEquals(setOf(2L), state.ready.collapsed)
            assertEquals(listOf(1L, 2L, 4L), state.content.ids())
            assertEquals(1, source.calls)
        }

    @Test
    fun noStoryInCache_headerFromThreadResponse() =
        runTest {
            source.gate = CompletableDeferred()
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            vm.uiState.test {
                assertNull(awaitItem().story)
                source.gate?.complete(Unit)
                assertEquals("Fresh title", awaitItem().story?.title)
            }
        }

    @Test
    fun noComments_isEmpty() =
        runTest {
            source.result = Result.success(Discussion(fresh, listOf(c(1, null))))
            assertEquals(CommentsContent.Empty, viewModel().uiState.value.content)
        }

    @Test
    fun failure_isError_thenRetrySucceeds() =
        runTest {
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(CommentsContent.Error, awaitItem().content)
                source.result = Result.success(Discussion(fresh, comments))
                vm.retry()
                assertEquals(CommentsContent.Loading, awaitItem().content)
                assertEquals(listOf(1L, 2L, 4L), awaitItem().content.ids())
            }
            assertEquals(2, source.calls)
        }

    @Test
    fun retry_whileLoading_isIgnored() =
        runTest {
            source.gate = CompletableDeferred()
            val vm = viewModel()
            vm.retry()
            assertEquals(1, source.calls)
            source.gate?.complete(Unit)
        }

    @Test
    fun refreshIfStale_loadsAgainAfterTenMinutes_andKeepsTheFolds() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            vm.toggle(1)
            now += 599_000L
            vm.refreshIfStale()
            assertEquals(1, source.calls)

            now += 1_000L
            source.result = Result.success(Discussion(fresh, comments + c(5)))
            vm.refreshIfStale()
            assertEquals(2, source.calls)
            assertEquals(
                listOf(1L, 4L, 5L),
                vm.uiState.value.content
                    .ids(),
            )
            assertEquals(2_600L, vm.uiState.value.nowEpochSec)
        }

    @Test
    fun refreshIfStale_failure_keepsTheShownThread() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            now += 600_000L
            source.result = Result.failure(IllegalStateException("offline"))
            vm.refreshIfStale()
            assertEquals(2, source.calls)
            assertEquals(
                listOf(1L, 2L, 4L),
                vm.uiState.value.content
                    .ids(),
            )
        }

    @Test
    fun header_keepsTheListsCommentCount_whenTheThreadHasFewer() =
        runTest {
            source.cached["1"] = story("1").copy(numComments = 879)
            source.result = Result.success(Discussion(fresh.copy(numComments = 790), comments))
            val vm = viewModel()
            assertEquals(
                879,
                vm.uiState.value.story
                    ?.numComments,
            )
            assertEquals(
                99,
                vm.uiState.value.story
                    ?.points,
            )
        }

    @Test
    fun toggle_expandsAndCollapsesSubtrees() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(listOf(1L, 2L, 4L), awaitItem().content.ids())
                vm.toggle(2) // expand
                awaitItem().let {
                    assertEquals(listOf(1L, 2L, 3L, 4L), it.content.ids())
                    assertEquals(emptySet<Long>(), it.ready.collapsed)
                }
                vm.toggle(1) // collapse the whole top-level thread
                awaitItem().let {
                    assertEquals(listOf(1L, 4L), it.content.ids())
                    assertEquals(setOf(1L), it.ready.collapsed)
                }
                vm.toggle(1)
                assertEquals(listOf(1L, 2L, 3L, 4L), awaitItem().content.ids())
            }
        }

    @Test
    fun toggle_withoutReplies_orBeforeLoaded_isIgnored() =
        runTest {
            val vm = viewModel() // Error state
            vm.toggle(1)
            assertEquals(CommentsContent.Error, vm.uiState.value.content)

            source.result = Result.success(Discussion(fresh, comments))
            vm.retry()
            val before = vm.uiState.value
            vm.toggle(4) // leaf
            vm.toggle(99) // unknown
            assertEquals(before, vm.uiState.value)
        }

    private fun CommentsUiState.masks() = ready.rows.associate { it.id to it.mask }

    @Test
    fun hide_turnsTheRowIntoAPlaceholder_keepingItsRepliesInTheList() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            vm.toggle(2) // expand 2 -> 3
            vm.hide(2)
            val state = vm.uiState.value
            assertEquals(listOf(1L, 2L, 3L, 4L), state.content.ids())
            assertEquals(CommentMask.HIDDEN, state.masks().getValue(2))
            assertEquals(CommentMask.NONE, state.masks().getValue(3))
            assertEquals(setOf(2L), moderation.hidden.value)
            // 1, 3 and 4 can be read.
            assertEquals(3, state.ready.total)
            vm.show(2)
            assertEquals(
                CommentMask.NONE,
                vm.uiState.value
                    .masks()
                    .getValue(2),
            )
            assertEquals(4, vm.uiState.value.ready.total)
        }

    @Test
    fun hide_keepsTheFoldsTheUserMade() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            vm.toggle(2) // expand
            vm.toggle(1) // collapse everything under 1
            vm.hide(4)
            assertEquals(
                listOf(1L, 4L),
                vm.uiState.value.content
                    .ids(),
            )
            assertEquals(setOf(1L), vm.uiState.value.ready.collapsed)
        }

    @Test
    fun block_masksEveryCommentByThatAuthor() =
        runTest {
            val twice = listOf(c(1, "one", Comment(2, "u4", "reply by u4", 500, emptyList())), c(4))
            source.result = Result.success(Discussion(fresh, twice))
            val vm = viewModel()
            vm.block("u4")
            assertEquals(
                CommentMask.BLOCKED,
                vm.uiState.value
                    .masks()
                    .getValue(4),
            )
            assertEquals(
                CommentMask.BLOCKED,
                vm.uiState.value
                    .masks()
                    .getValue(2),
            )
            assertEquals(
                CommentMask.NONE,
                vm.uiState.value
                    .masks()
                    .getValue(1),
            )
            assertEquals(1, vm.uiState.value.ready.total)
            moderation.unblock("u4")
            assertEquals(
                CommentMask.NONE,
                vm.uiState.value
                    .masks()
                    .getValue(4),
            )
        }

    @Test
    fun savedChoices_areAppliedOnTheFirstLoad() =
        runTest {
            moderation.hidden.value = setOf(1L)
            moderation.blocked.value = setOf("u4")
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            assertEquals(
                CommentMask.HIDDEN,
                vm.uiState.value
                    .masks()
                    .getValue(1),
            )
            assertEquals(
                CommentMask.BLOCKED,
                vm.uiState.value
                    .masks()
                    .getValue(4),
            )
        }

    @Test
    fun hidingEverything_stillShowsTheThread_notTheEmptyState() =
        runTest {
            source.result = Result.success(Discussion(fresh, listOf(c(1))))
            val vm = viewModel()
            vm.hide(1)
            assertEquals(
                CommentMask.HIDDEN,
                vm.uiState.value
                    .masks()
                    .getValue(1),
            )
            assertEquals(0, vm.uiState.value.ready.total)
        }

    @Test
    fun changesWhileFailed_doNotBringBackRows() =
        runTest {
            val vm = viewModel() // Error state
            vm.hide(1)
            assertEquals(CommentsContent.Error, vm.uiState.value.content)
        }

    @Test
    fun report_opensTheDialogWithTheCommentsDetails() =
        runTest {
            source.result = Result.success(Discussion(fresh, listOf(c(1, "Hello <i>there</i>"))))
            val vm = viewModel()
            vm.report(1)
            val draft = vm.uiState.value.reporting
            assertEquals(ReportDraft("1", 1L, "u1", "Hello there"), draft)
            vm.dismissReport()
            assertNull(vm.uiState.value.reporting)
            assertEquals(emptySet<Long>(), moderation.hidden.value) // cancelling hides nothing
        }

    @Test
    fun finishReport_hidesTheCommentAndClosesTheDialog() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            vm.report(4)
            vm.finishReport()
            assertNull(vm.uiState.value.reporting)
            assertEquals(setOf(4L), moderation.hidden.value)
            assertEquals(
                CommentMask.HIDDEN,
                vm.uiState.value
                    .masks()
                    .getValue(4),
            )
        }

    @Test
    fun report_ofAnUnknownComment_isIgnored() =
        runTest {
            source.result = Result.success(Discussion(fresh, comments))
            val vm = viewModel()
            vm.report(99)
            assertNull(vm.uiState.value.reporting)
        }
}
