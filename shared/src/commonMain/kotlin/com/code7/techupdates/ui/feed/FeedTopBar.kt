package com.code7.techupdates.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_search_clear
import com.code7.techupdates.resources.feed_search_close
import com.code7.techupdates.resources.feed_search_hint
import com.code7.techupdates.resources.feed_search_open
import com.code7.techupdates.resources.feed_search_prefix
import com.code7.techupdates.resources.feed_wordmark_name
import com.code7.techupdates.resources.feed_wordmark_path
import com.code7.techupdates.resources.ic_back
import com.code7.techupdates.resources.ic_close
import com.code7.techupdates.resources.ic_search
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.MonoFamily
import com.code7.techupdates.ui.theme.PreviewUiMode
import com.code7.techupdates.ui.theme.meta
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val BarHeight = 52.dp
private val TouchSize = 48.dp
private val FieldHeight = 38.dp
private val FieldShape = RoundedCornerShape(11.dp)
private val WordmarkPathSize = 14.sp
private val SearchTextStyle: TextStyle
    @Composable get() = TextStyle(fontFamily = MonoFamily, fontSize = 15.sp, fontWeight = FontWeight.Medium)

/**
 * Wordmark and search; while [searching], a search field instead. With a [header] (the window is Expanded, the
 * sidebar has the wordmark) the title of the screen and its [headerDetail] stand in for the wordmark.
 */
@Composable
internal fun FeedTopBar(
    searching: Boolean,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    testPrefix: String = "news",
    header: String? = null,
    headerDetail: String? = null,
) {
    if (searching) {
        Bar {
            IconButton(onClick = onCloseSearch, modifier = Modifier.testTag("$testPrefix-search-close")) {
                Icon(
                    painterResource(Res.drawable.ic_back),
                    stringResource(Res.string.feed_search_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            SearchField(
                searchText,
                onSearchTextChange,
                Modifier.weight(1f).padding(end = 6.dp),
                testPrefix,
            )
        }
    } else {
        Bar {
            if (header == null) {
                Wordmark(Modifier.weight(1f).padding(start = 12.dp))
            } else {
                Header(header, headerDetail, Modifier.weight(1f).padding(start = 12.dp))
            }
            IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("$testPrefix-search")) {
                Icon(
                    painterResource(Res.drawable.ic_search),
                    stringResource(Res.string.feed_search_open),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Bar(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier =
            Modifier
                .contentWidth()
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .heightIn(min = BarHeight)
                .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun Header(
    title: String,
    detail: String?,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(start = 12.dp).testTag("feed-header-count"),
            )
        }
    }
}

@Composable
internal fun Wordmark(modifier: Modifier = Modifier) {
    val path =
        SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            fontFamily = MonoFamily,
            fontSize = WordmarkPathSize,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
        )
    Text(
        text =
            buildAnnotatedString {
                append(stringResource(Res.string.feed_wordmark_name))
                withStyle(path) { append(stringResource(Res.string.feed_wordmark_path)) }
            },
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun SearchField(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testPrefix: String = "news",
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    val hint = stringResource(Res.string.feed_search_hint)
    // Opening on an existing search puts the caret after it.
    var value by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    // Edits reported through [onTextChange] that have not come back as [text] yet, oldest first.
    val reported = remember { mutableListOf<String>() }
    val edit: (TextFieldValue) -> Unit = {
        val changed = it.text != value.text
        value = it
        if (changed) {
            reported += it.text
            onTextChange(it.text)
        }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    // The field owns what is typed: [text] comes back late, and drawing it would wipe letters typed meanwhile.
    // Only a text that was not typed here (a search changed from outside) replaces it.
    LaunchedEffect(text) {
        val echo = reported.indexOf(text)
        if (echo >= 0) {
            reported.subList(0, echo + 1).clear()
        } else if (text != value.text) {
            reported.clear()
            value = TextFieldValue(text, TextRange(text.length))
        }
    }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        BasicTextField(
            value = value,
            onValueChange = edit,
            singleLine = true,
            textStyle = SearchTextStyle.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("$testPrefix-search-field"),
            decorationBox = { input -> SearchFieldFrame(hint.takeIf { value.text.isEmpty() }, input) },
        )
        if (value.text.isNotEmpty()) {
            ClearButton(
                onClick = { edit(TextFieldValue()) },
                modifier = Modifier.align(Alignment.CenterEnd).testTag("$testPrefix-search-clear"),
            )
        }
    }
}

/** The visible field, centred in a full touch target; the end padding leaves room for [ClearButton]. */
@Composable
private fun SearchFieldFrame(
    hint: String?,
    input: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.heightIn(min = TouchSize), contentAlignment = Alignment.Center) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = FieldHeight)
                    .background(colors.surfaceContainer, FieldShape)
                    .border(1.dp, colors.primary, FieldShape)
                    .padding(start = 12.dp, end = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.feed_search_prefix),
                style = SearchTextStyle,
                color = colors.primary,
                // Decorative: not part of the typed text.
                modifier = Modifier.clearAndSetSemantics {},
            )
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f)) {
                if (hint != null) {
                    Text(
                        text = hint,
                        style = SearchTextStyle,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                input()
            }
        }
    }
}

@Composable
private fun ClearButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onClick, modifier = modifier.size(TouchSize)) {
        Box(
            Modifier.size(22.dp).background(colors.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(Res.drawable.ic_close),
                stringResource(Res.string.feed_search_clear),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = PreviewUiMode.NIGHT)
@Composable
private fun FeedTopBarPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Column {
                FeedTopBar(false, "", {}, {}, {})
                FeedTopBar(true, "", {}, {}, {})
                FeedTopBar(true, "linux", {}, {}, {})
            }
        }
    }
}
