package com.code7.techupdates.ui.topics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.TopicPreview
import com.code7.techupdates.data.TopicSaveResult
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.domain.KeywordMatch
import com.code7.techupdates.domain.TopicLimits
import com.code7.techupdates.domain.cleanKeywords
import com.code7.techupdates.ui.Routes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The form of "Add a topic" and, with [Routes.ARG_ID] in [savedState], of "Edit topic". What was typed is in
 * [savedState], so it outlives the process. The keywords are checked with [preview] once they have stayed the same for
 * [PREVIEW_DEBOUNCE_MS]; newer ones cancel the check.
 */
@Suppress("TooManyFunctions") // one entry point per user action
class EditTopicViewModel(
    private val settings: TopicSettings,
    private val preview: TopicPreview,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val editedId: String? = savedState[Routes.ARG_ID]

    /** The name the store refused as taken. */
    private var takenName: String? = null

    /** Save was pressed, so empty fields are now said to be missing. */
    private var askedToSave = false

    private val state = MutableStateFlow(restored())

    val uiState: StateFlow<EditTopicUiState> = state.asStateFlow()

    init {
        if (state.value.isLoading) viewModelScope.launch { load() }
        viewModelScope.launch { check() }
    }

    fun onNameChange(name: String) = edit { it.copy(name = name.take(LONGEST_NAME_KEPT)) }

    /** A comma (or a new line, from a paste) ends a keyword. */
    fun onInputChange(text: String) {
        val kept = text.take(LONGEST_INPUT_KEPT)
        edit {
            if (',' !in kept && '\n' !in kept) {
                it.copy(input = kept)
            } else {
                it.copy(keywords = cleanKeywords(it.keywords + kept.split(',', '\n')).take(MOST_CHIPS), input = "")
            }
        }
    }

    fun commitInput() {
        if (state.value.input.isNotEmpty()) edit { it.copy(keywords = it.allKeywords().take(MOST_CHIPS), input = "") }
    }

    fun removeKeyword(keyword: String) = edit { it.copy(keywords = it.keywords - keyword) }

    fun save() {
        if (state.value.isLoading || state.value.saving || state.value.done != null) return
        askedToSave = true
        commitInput()
        state.update(::validated)
        val draft = state.value
        if (draft.nameError != null || draft.keywordError != null) return
        state.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch { store(draft.name, draft.keywords) }
    }

    private suspend fun store(
        name: String,
        keywords: List<String>,
    ) {
        val result =
            try {
                if (editedId == null) settings.add(name, keywords) else settings.update(editedId, name, keywords)
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception,
            ) {
                // Not written, for example on a full disk: the text stays, to try again.
                TopicSaveResult.INVALID
            }
        when (result) {
            TopicSaveResult.SAVED -> {
                val done = EditTopicDone(if (editedId == null) idOf(name) else null)
                state.update { it.copy(done = done) }
            }

            TopicSaveResult.NAME_TAKEN -> {
                takenName = KeywordMatch.collapseSpaces(name)
                state.update { validated(it.copy(saving = false)) }
            }

            TopicSaveResult.LIMIT_REACHED -> {
                state.update { it.copy(saving = false, saveError = SaveError.LIMIT_REACHED) }
            }

            TopicSaveResult.INVALID -> {
                state.update { it.copy(saving = false, saveError = SaveError.INVALID) }
            }
        }
    }

    /** The id of the topic just added, once [TopicSettings.topics] has it. Names are unique. */
    private suspend fun idOf(name: String): String {
        val clean = KeywordMatch.collapseSpaces(name)
        return settings.topics
            .mapNotNull { topics -> topics.firstOrNull { it.builtIn == null && it.name == clean }?.id }
            .first()
    }

    private suspend fun load() {
        val topic = settings.topics.first().firstOrNull { it.id == editedId && it.builtIn == null }
        if (topic == null) {
            state.update { it.copy(done = EditTopicDone(null)) }
        } else {
            edit { it.copy(isLoading = false, name = topic.label, keywords = topic.keywords) }
        }
    }

    private suspend fun check() {
        state
            .map { if (it.keywordError == null) it.allKeywords() else emptyList() }
            .distinctUntilChangedBy { words -> words.map(String::lowercase) }
            .collectLatest { words ->
                state.update { it.copy(preview = TopicCheck.None) }
                if (words.isEmpty()) return@collectLatest
                delay(PREVIEW_DEBOUNCE_MS)
                state.update { it.copy(preview = TopicCheck.Checking) }
                val result = preview.check(words)
                // An answer for keywords that have since changed is dropped.
                currentCoroutineContext().ensureActive()
                state.update { it.copy(preview = TopicCheck.Answered(result)) }
            }
    }

    private fun restored(): EditTopicUiState {
        val isNew = editedId == null
        val hasDraft = savedState.get<Boolean>(KEY_DRAFT) == true
        val draft =
            EditTopicUiState(
                isNew = isNew,
                isLoading = !isNew && !hasDraft,
                name = savedState.get<String>(KEY_NAME).orEmpty(),
                keywords = savedState.get<List<String>>(KEY_KEYWORDS).orEmpty(),
                input = savedState.get<String>(KEY_INPUT).orEmpty(),
            )
        return validated(draft)
    }

    /**
     * A change by the user: kept in [savedState], and it takes back what the last save was told. During a save nothing
     * changes, because what is being saved would not have it.
     */
    private fun edit(change: (EditTopicUiState) -> EditTopicUiState) {
        if (state.value.saving) return
        state.update { validated(change(it).copy(saveError = null)) }
        val now = state.value
        if (now.isLoading) return
        savedState[KEY_DRAFT] = true
        savedState[KEY_NAME] = now.name
        savedState[KEY_KEYWORDS] = ArrayList(now.keywords)
        savedState[KEY_INPUT] = now.input
    }

    private fun validated(draft: EditTopicUiState): EditTopicUiState {
        val name = KeywordMatch.collapseSpaces(draft.name)
        val words = draft.allKeywords()
        val nameError =
            when {
                name.equals(takenName, ignoreCase = true) -> NameError.TAKEN
                name.length > TopicLimits.MAX_NAME_LENGTH -> NameError.TOO_LONG
                name.isEmpty() && askedToSave -> NameError.MISSING
                else -> null
            }
        val keywordError =
            when {
                words.size > TopicLimits.MAX_KEYWORDS -> KeywordError.TOO_MANY
                words.any { it.length > TopicLimits.MAX_KEYWORD_LENGTH } -> KeywordError.TOO_LONG
                words.sumOf { it.length } > TopicLimits.MAX_KEYWORDS_LENGTH -> KeywordError.TOGETHER_TOO_LONG
                words.isEmpty() && askedToSave -> KeywordError.MISSING
                else -> null
            }
        return draft.copy(nameError = nameError, keywordError = keywordError)
    }

    private fun EditTopicUiState.allKeywords(): List<String> = cleanKeywords(keywords + input)

    companion object {
        const val PREVIEW_DEBOUNCE_MS = 600L

        /** Far over the limits, which are said and not cut, but a pasted page must not fill the saved state. */
        private const val LONGEST_NAME_KEPT = 200
        private const val LONGEST_INPUT_KEPT = 1_000
        private const val MOST_CHIPS = 30

        private const val KEY_DRAFT = "draft"
        private const val KEY_NAME = "name"
        private const val KEY_KEYWORDS = "keywords"
        private const val KEY_INPUT = "input"

        val Factory =
            viewModelFactory {
                initializer {
                    val container = AppGraph.container
                    EditTopicViewModel(container.topicSettings, container.topicPreview, createSavedStateHandle())
                }
            }
    }
}
