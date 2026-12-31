package com.code7.techupdates.ui.topics

import com.code7.techupdates.data.TopicPreviewResult

/** What is wrong with the name; shown at the name field. */
enum class NameError { MISSING, TOO_LONG, TAKEN }

/** What is wrong with the keywords; shown at the keyword field. */
enum class KeywordError { MISSING, TOO_MANY, TOO_LONG, TOGETHER_TOO_LONG }

/** Why a save that looked fine was refused; shown above the button. */
enum class SaveError { LIMIT_REACHED, INVALID }

/** The check of what the keywords would bring. It never stops a save. */
sealed interface TopicCheck {
    /** Nothing to say: no keywords, or they changed a moment ago. */
    data object None : TopicCheck

    data object Checking : TopicCheck

    data class Answered(
        val result: TopicPreviewResult,
    ) : TopicCheck {
        /** Fewer stories than make a useful topic, and no more hits that could raise the number. */
        val isLittle: Boolean
            get() = result is TopicPreviewResult.Found && !result.more && result.count < ENOUGH
    }
}

/** The screen is done and closes; [addedId] is the topic that was added, null after an edit. */
data class EditTopicDone(
    val addedId: String?,
)

/** "Add a topic" and "Edit topic". */
data class EditTopicUiState(
    val isNew: Boolean = true,
    /** The topic to edit is being read. */
    val isLoading: Boolean = false,
    val name: String = "",
    /** The keyword chips. */
    val keywords: List<String> = emptyList(),
    /** Text in the keyword field that is not a chip yet; it counts when saving. */
    val input: String = "",
    val nameError: NameError? = null,
    val keywordError: KeywordError? = null,
    val saveError: SaveError? = null,
    val preview: TopicCheck = TopicCheck.None,
    val saving: Boolean = false,
    val done: EditTopicDone? = null,
)

/** UI callbacks, defaulted for previews. */
data class EditTopicActions(
    val onBack: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onInputChange: (String) -> Unit = {},
    /** Enter, or the keyword field was left. */
    val onCommitInput: () -> Unit = {},
    val onRemoveKeyword: (String) -> Unit = {},
    val onSave: () -> Unit = {},
)

private const val ENOUGH = 5
