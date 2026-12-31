package com.code7.techupdates.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.topics_keywords
import com.code7.techupdates.resources.topics_remove_keyword
import com.code7.techupdates.ui.theme.code
import com.code7.techupdates.ui.theme.hot
import org.jetbrains.compose.resources.stringResource

/**
 * Stands before the typed text. A soft keyboard sends nothing for Backspace in an empty field, but deleting this
 * character is a change like any other.
 */
private const val GUARD = "\u200B"

/** The keyword chips in one box, with their own small input after them. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun KeywordField(
    state: EditTopicUiState,
    actions: EditTopicActions,
) {
    val colors = MaterialTheme.colorScheme
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Without focus it is the border of the name field above: an empty field has to be found by it.
    val border =
        when {
            state.keywordError != null -> colors.hot
            focused -> colors.primary
            else -> colors.outline
        }
    val shape = RoundedCornerShape(12.dp)
    FlowRow(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainer)
            .border(1.dp, border, shape)
            // A tap beside the chips goes to the input; screen readers go to the input itself.
            .pointerInput(requester) { detectTapGestures { requester.requestFocus() } }
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        state.keywords.forEach { keyword -> KeywordChip(keyword) { actions.onRemoveKeyword(keyword) } }
        KeywordInput(
            state,
            actions,
            Modifier
                .weight(1f)
                // Empty, it fits beside the chips; with text it takes a line of its own when the rest is too narrow.
                .widthIn(min = if (state.input.isEmpty()) 48.dp else 144.dp)
                .focusRequester(requester)
                .onFocusChanged {
                    // A screen that is torn down (a rotation) also takes the focus: that is not leaving the field.
                    val left = focused && !it.isFocused && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                    if (left) actions.onCommitInput()
                    focused = it.isFocused
                },
        )
    }
}

@Composable
private fun KeywordInput(
    state: EditTopicUiState,
    actions: EditTopicActions,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val label = stringResource(Res.string.topics_keywords)
    val text = GUARD + state.input
    var last by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    // The view model may change the text (a chip was made of it): then the cursor goes to the end.
    val value = if (last.text == text) last else TextFieldValue(text, TextRange(text.length))
    BasicTextField(
        value = value,
        onValueChange = { new ->
            if (new.text.isEmpty() && state.input.isEmpty()) {
                state.keywords.lastOrNull()?.let(actions.onRemoveKeyword)
                last = value
            } else {
                val typed = new.text.replace(GUARD, "")
                // The cursor stays behind the guard.
                val selection =
                    if (new.text.startsWith(GUARD)) {
                        TextRange(maxOf(1, new.selection.start), maxOf(1, new.selection.end))
                    } else {
                        TextRange(typed.length + 1)
                    }
                last = new.copy(text = GUARD + typed, selection = selection)
                if (typed != state.input) actions.onInputChange(typed)
            }
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.code.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
        // With text the keyboard stays for the next keyword; Enter on an empty field closes it.
        keyboardActions =
            KeyboardActions(
                onDone = { if (state.input.isBlank()) focusManager.clearFocus() else actions.onCommitInput() },
            ),
        decorationBox = { field ->
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { field() }
        },
        modifier = modifier.testTag("topic-keyword-input").semantics { contentDescription = label },
    )
}

/** A keyword; a tap anywhere on it removes it. */
@Composable
private fun KeywordChip(
    keyword: String,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(9.dp)
    val remove = stringResource(Res.string.topics_remove_keyword, keyword)
    Row(
        Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onRemove)
            .testTag("topic-keyword-$keyword")
            .semantics { contentDescription = remove }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(keyword, style = MaterialTheme.typography.code, color = colors.onSurface)
        Icon(CloseIcon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(12.dp))
    }
}
