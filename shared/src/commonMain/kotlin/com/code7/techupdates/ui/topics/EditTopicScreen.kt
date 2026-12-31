package com.code7.techupdates.ui.topics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.domain.TopicLimits
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.topics_add
import com.code7.techupdates.resources.topics_add_anyway
import com.code7.techupdates.resources.topics_add_named
import com.code7.techupdates.resources.topics_add_unnamed
import com.code7.techupdates.resources.topics_edit_title
import com.code7.techupdates.resources.topics_error_invalid
import com.code7.techupdates.resources.topics_error_keyword_long
import com.code7.techupdates.resources.topics_error_keywords_many
import com.code7.techupdates.resources.topics_error_keywords_missing
import com.code7.techupdates.resources.topics_error_keywords_total
import com.code7.techupdates.resources.topics_error_name_long
import com.code7.techupdates.resources.topics_error_name_missing
import com.code7.techupdates.resources.topics_error_name_taken
import com.code7.techupdates.resources.topics_keywords
import com.code7.techupdates.resources.topics_keywords_hint
import com.code7.techupdates.resources.topics_limit
import com.code7.techupdates.resources.topics_name
import com.code7.techupdates.resources.topics_save
import com.code7.techupdates.resources.topics_save_anyway
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.sources.SourcesTopBar
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import com.code7.techupdates.ui.theme.hot
import kotlinx.coroutines.Dispatchers
import org.jetbrains.compose.resources.stringResource

private val FieldShape = RoundedCornerShape(12.dp)

/** [onDone] closes the screen after a save, with the id of an added topic. */
@Composable
fun EditTopicRoute(
    onBack: () -> Unit,
    onDone: (addedId: String?) -> Unit,
    viewModel: EditTopicViewModel = viewModel(factory = EditTopicViewModel.Factory),
) {
    // Immediate: a text field must get its own text back in the same frame, or the cursor jumps.
    val state by viewModel.uiState.collectAsStateWithLifecycle(context = Dispatchers.Main.immediate)
    val actions =
        remember(viewModel, onBack) {
            EditTopicActions(
                onBack = onBack,
                onNameChange = viewModel::onNameChange,
                onInputChange = viewModel::onInputChange,
                onCommitInput = viewModel::commitInput,
                onRemoveKeyword = viewModel::removeKeyword,
                onSave = viewModel::save,
            )
        }
    LaunchedEffect(state.done) { state.done?.let { onDone(it.addedId) } }
    EditTopicScreen(state, actions)
}

@Composable
fun EditTopicScreen(
    state: EditTopicUiState,
    actions: EditTopicActions,
) {
    val title = if (state.isNew) Res.string.topics_add else Res.string.topics_edit_title
    Scaffold(topBar = { SourcesTopBar(actions.onBack, title) }) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(scaffoldPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .testTag("topic-editor"),
            ) {
                Column(
                    Modifier
                        .contentWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + LocalBottomEdge.current),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (!state.isLoading) Form(state, actions)
                }
            }
        }
    }
}

@Composable
private fun Form(
    state: EditTopicUiState,
    actions: EditTopicActions,
) {
    NameField(state, actions.onNameChange)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(stringResource(Res.string.topics_keywords))
        KeywordField(state, actions)
        val error = state.keywordError
        if (error == null) {
            Text(
                stringResource(Res.string.topics_keywords_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ErrorText(keywordErrorText(error), "topic-keywords-error")
        }
    }
    TopicPreviewSection(state.preview)
    state.saveError?.let {
        val text =
            when (it) {
                SaveError.LIMIT_REACHED -> stringResource(Res.string.topics_limit, TopicLimits.MAX_OWN_TOPICS)
                SaveError.INVALID -> stringResource(Res.string.topics_error_invalid)
            }
        ErrorText(text, "topic-save-error")
    }
    Button(
        onClick = actions.onSave,
        enabled = !state.saving,
        shape = FieldShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("topic-save"),
    ) {
        Text(saveLabel(state), style = MaterialTheme.typography.titleSmall)
    }
}

/** The fields say their labels themselves, so the text above them is not read a second time. */
@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.clearAndSetSemantics {})
}

@Composable
private fun NameField(
    state: EditTopicUiState,
    onChange: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(Res.string.topics_name)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        OutlinedTextField(
            value = state.name,
            onValueChange = onChange,
            singleLine = true,
            isError = state.nameError != null,
            shape = FieldShape,
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainer,
                    unfocusedContainerColor = colors.surfaceContainer,
                    errorContainerColor = colors.surfaceContainer,
                    // As the keyword field below it.
                    unfocusedBorderColor = colors.outlineVariant,
                    errorBorderColor = colors.hot,
                    errorCursorColor = colors.hot,
                ),
            keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("topic-name").semantics { contentDescription = label },
        )
        state.nameError?.let { ErrorText(nameErrorText(it), "topic-name-error") }
    }
}

@Composable
private fun ErrorText(
    text: String,
    tag: String,
) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.hot,
        modifier = Modifier.testTag(tag).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun nameErrorText(error: NameError): String =
    when (error) {
        NameError.MISSING -> stringResource(Res.string.topics_error_name_missing)
        NameError.TOO_LONG -> stringResource(Res.string.topics_error_name_long, TopicLimits.MAX_NAME_LENGTH)
        NameError.TAKEN -> stringResource(Res.string.topics_error_name_taken)
    }

@Composable
private fun keywordErrorText(error: KeywordError): String =
    when (error) {
        KeywordError.MISSING -> {
            stringResource(Res.string.topics_error_keywords_missing)
        }

        KeywordError.TOO_MANY -> {
            stringResource(Res.string.topics_error_keywords_many, TopicLimits.MAX_KEYWORDS)
        }

        KeywordError.TOO_LONG -> {
            stringResource(Res.string.topics_error_keyword_long, TopicLimits.MAX_KEYWORD_LENGTH)
        }

        KeywordError.TOGETHER_TOO_LONG -> {
            stringResource(Res.string.topics_error_keywords_total, TopicLimits.MAX_KEYWORDS_LENGTH)
        }
    }

/** "Add Linux" or "Save"; "anyway" under the warning. */
@Composable
private fun saveLabel(state: EditTopicUiState): String {
    val little = (state.preview as? TopicCheck.Answered)?.isLittle == true
    val name = state.name.trim()
    return when {
        little -> stringResource(if (state.isNew) Res.string.topics_add_anyway else Res.string.topics_save_anyway)
        !state.isNew -> stringResource(Res.string.topics_save)
        name.isEmpty() -> stringResource(Res.string.topics_add_unnamed)
        else -> stringResource(Res.string.topics_add_named, name)
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun EditTopicScreenPreview() {
    Code7Theme(dynamicColor = false) {
        EditTopicScreen(
            EditTopicUiState(name = "Linux", keywords = listOf("linux", "ubuntu", "kernel")),
            EditTopicActions(),
        )
    }
}
