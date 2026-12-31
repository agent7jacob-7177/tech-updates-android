package com.code7.techupdates.ui.comments

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.CommentModeration
import com.code7.techupdates.data.Discussion
import com.code7.techupdates.data.DiscussionSource
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.domain.Comment
import com.code7.techupdates.domain.CommentReport
import com.code7.techupdates.domain.CommentThread
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.ReportDraft
import com.code7.techupdates.ui.Routes
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The HN discussion of one story (port of JS `renderComments` / `commentNode`). The header shows
 * the story from the feed cache right away; the thread (and fresh story data) comes from
 * `items/{id}`. Deeper replies start collapsed like the web app; [toggle] collapses or expands a
 * subtree. Comments the user hid, reported or blocked ([moderation]) stay in the list as placeholder
 * rows, so their replies remain reachable.
 */
@Suppress("TooManyFunctions") // one function per user action
class CommentsViewModel(
    private val storyId: String,
    private val source: DiscussionSource,
    private val moderation: CommentModeration,
    private val nowMillis: () -> Long = ::currentTimeMillis,
    topicSettings: TopicSettings? = null,
) : ViewModel() {
    private val state =
        MutableStateFlow(
            CommentsUiState(
                storyId,
                story = source.story(storyId),
                nowEpochSec = nowEpochSec(),
                // No tag until the topics are read.
                topics = if (topicSettings == null) FeedTopic.Defaults else emptyList(),
            ),
        )
    private var thread = CommentThread.EMPTY
    private var comments: List<Comment>? = null
    private var hidden: Set<Long> = emptySet()
    private var blocked: Set<String> = emptySet()
    private var loadJob: Job? = null

    val uiState: StateFlow<CommentsUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            topicSettings?.topics?.collect { all -> state.update { it.copy(topics = all) } }
        }
        load()
        viewModelScope.launch {
            combine(moderation.hiddenIds, moderation.blockedAuthors) { ids, authors -> ids to authors.toSet() }
                .collect { (ids, authors) ->
                    hidden = ids
                    blocked = authors
                    rebuild(first = false)
                }
        }
    }

    /** "Try again" after the thread failed to load. */
    fun retry() {
        if (loadJob?.isActive == true) return
        load()
    }

    /**
     * Loads the thread again when the shown one is older than [STALE_AFTER_SEC]. The panel of wide windows keeps this
     * model, so without it a story picked again hours later would show the old comments. The shown thread and its folds
     * stay until the new one is there, and when it can't be loaded.
     */
    fun refreshIfStale() {
        val shown = state.value
        val loaded = shown.content is CommentsContent.Ready || shown.content == CommentsContent.Empty
        if (!loaded || loadJob?.isActive == true || nowEpochSec() - shown.nowEpochSec < STALE_AFTER_SEC) return
        loadJob = viewModelScope.launch { source.discussion(storyId).onSuccess { show(it, first = false) } }
    }

    /** Collapses or expands the replies of comment [id]; ignored for comments without replies. */
    fun toggle(id: Long) {
        state.update { current ->
            val ready = current.content as? CommentsContent.Ready ?: return@update current
            if (id !in thread.collapsibleIds) return@update current
            val collapsed = if (id in ready.collapsed) ready.collapsed - id else ready.collapsed + id
            current.copy(content = ready.copy(rows = thread.visible(collapsed), collapsed = collapsed))
        }
    }

    private fun load() {
        state.update { it.copy(content = CommentsContent.Loading) }
        loadJob =
            viewModelScope.launch {
                source.discussion(storyId).fold(
                    onSuccess = { show(it, first = true) },
                    onFailure = { state.update { it.copy(content = CommentsContent.Error) } },
                )
            }
    }

    /**
     * The thread leaves out deleted comments, so its own count can be lower than Hacker News' total, which the lists
     * and the reader show; the header keeps the higher one so that a list and the panel beside it agree.
     */
    private fun show(
        discussion: Discussion,
        first: Boolean,
    ) {
        comments = discussion.comments
        rebuild(first) {
            val listed = source.story(storyId)?.numComments ?: 0
            val story = discussion.story.copy(numComments = maxOf(discussion.story.numComments, listed))
            it.copy(story = story, nowEpochSec = nowEpochSec())
        }
    }

    /** Hides comment [id] (the "Show" row brings it back). */
    fun hide(id: Long) {
        viewModelScope.launch { moderation.hide(id) }
    }

    fun show(id: Long) {
        viewModelScope.launch { moderation.show(id) }
    }

    /** Blocks [author]: all their comments, in every thread, become "blocked user" rows. */
    fun block(author: String) {
        viewModelScope.launch { moderation.block(author) }
    }

    /** Opens the "Report comment" dialog for comment [id]. */
    fun report(id: Long) {
        val node = thread.nodes.firstOrNull { it.id == id } ?: return
        val draft = ReportDraft(storyId, id, node.author, CommentReport.excerptOf(node.html))
        state.update { it.copy(reporting = draft) }
    }

    fun dismissReport() {
        state.update { it.copy(reporting = null) }
    }

    /** The report was sent (or the HN item opened): closes the dialog and hides the comment. */
    fun finishReport() {
        val draft = state.value.reporting ?: return
        state.update { it.copy(reporting = null) }
        hide(draft.commentId)
    }

    /**
     * Builds the rows from the loaded comments and the current hidden / blocked sets, then applies
     * [extra] to the state in the same update. A rebuild keeps the folds the user made.
     */
    private fun rebuild(
        first: Boolean,
        extra: (CommentsUiState) -> CommentsUiState = { it },
    ) {
        val loaded = comments ?: return
        thread = CommentThread.of(loaded, hidden, blocked)
        state.update { current ->
            // A change of hidden / blocked while the thread is (re)loading or failed must not bring back stale rows.
            if (!first && current.content !is CommentsContent.Ready && current.content != CommentsContent.Empty) {
                return@update current
            }
            val content =
                if (thread.isEmpty) {
                    CommentsContent.Empty
                } else {
                    val kept = (current.content as? CommentsContent.Ready)?.collapsed
                    val collapsed =
                        if (first || kept == null) {
                            thread.defaultCollapsed()
                        } else {
                            kept.filterTo(HashSet()) { it in thread.collapsibleIds }
                        }
                    CommentsContent.Ready(thread.visible(collapsed), collapsed, thread.total)
                }
            extra(current).copy(content = content)
        }
    }

    private fun nowEpochSec() = nowMillis() / MILLIS_PER_SECOND

    companion object {
        private const val MILLIS_PER_SECOND = 1000L
        private const val STALE_AFTER_SEC = 600L

        /** A model for [storyId] that does not read it from the navigation arguments (the panel of wide windows). */
        fun factoryFor(storyId: String) =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    CommentsViewModel(
                        storyId = storyId,
                        source = container.storyRepository,
                        moderation = container.commentModeration,
                        topicSettings = container.topicSettings,
                    )
                }
            }

        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    val handle: SavedStateHandle = createSavedStateHandle()
                    CommentsViewModel(
                        storyId = checkNotNull(handle.get<String>(Routes.ARG_ID)) { "story id missing" },
                        source = container.storyRepository,
                        moderation = container.commentModeration,
                        topicSettings = container.topicSettings,
                    )
                }
            }
    }
}
