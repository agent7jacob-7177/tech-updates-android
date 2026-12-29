package com.code7.techupdates.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.data.Discovery
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.add_source_field
import com.code7.techupdates.resources.add_source_hint
import com.code7.techupdates.resources.add_source_limit
import com.code7.techupdates.resources.add_source_limit_title
import com.code7.techupdates.resources.ic_globe
import com.code7.techupdates.resources.sources_add
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.feed.RequestFeedbackEffect
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** [onBack] also closes the screen once the site is added. */
@Composable
fun AddSourceRoute(
    onBack: () -> Unit,
    viewModel: AddSourceViewModel = viewModel(factory = AddSourceViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onBack) {
            AddSourceActions(onBack, viewModel::find, viewModel::addressChanged, viewModel::add, viewModel::retry)
        }
    RequestFeedbackEffect(viewModel.requestFeedback)
    LaunchedEffect(state.lookup) { if (state.lookup == Lookup.Added) onBack() }
    AddSourceScreen(state, actions)
}

/** [initialAddress] is what the field starts with (previews and screenshots). */
@Composable
fun AddSourceScreen(
    state: AddSourceUiState,
    actions: AddSourceActions,
    initialAddress: String = "",
) {
    var address by rememberSaveable { mutableStateOf(initialAddress) }
    val keyboard = LocalSoftwareKeyboardController.current
    val find = {
        keyboard?.hide()
        actions.onFind(address)
    }
    val retry = {
        keyboard?.hide()
        actions.onRetry(address)
    }
    Scaffold(topBar = { SourcesTopBar(actions.onBack, Res.string.sources_add) }) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .testTag("add-source"),
            ) {
                Column(
                    Modifier
                        .contentWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + LocalBottomEdge.current),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.atLimit && state.lookup != Lookup.Added && state.lookup !is Lookup.Adding) {
                        Notice(
                            stringResource(Res.string.add_source_limit_title, SourceSettings.MAX_CUSTOM),
                            stringResource(Res.string.add_source_limit),
                        )
                    } else {
                        AddressField(
                            address,
                            onChange = {
                                if (it != address) {
                                    address = it
                                    actions.onAddressChanged()
                                }
                            },
                            onFind = find,
                        )
                        LookupContent(state, address.isNotBlank(), find, retry, actions.onAdd)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddressField(
    address: String,
    onChange: (String) -> Unit,
    onFind: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val label = stringResource(Res.string.add_source_field)
        // The field says the label itself, so the text above it is not read a second time.
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.clearAndSetSemantics {})
        OutlinedTextField(
            value = address,
            onValueChange = onChange,
            singleLine = true,
            placeholder = { Text(stringResource(Res.string.add_source_hint)) },
            leadingIcon = {
                Icon(painterResource(Res.drawable.ic_globe), contentDescription = null, Modifier.size(18.dp))
            },
            shape = ButtonShape,
            keyboardOptions =
                KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onFind() }),
            modifier = Modifier.fillMaxWidth().testTag("add-source-address").semantics { contentDescription = label },
        )
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun AddSourceScreenPreview() {
    Code7Theme(dynamicColor = false) {
        AddSourceScreen(
            AddSourceUiState(Lookup.Answer(Discovery.NoFeed("bloomberg.com"))),
            AddSourceActions(),
            initialAddress = "bloomberg.com",
        )
    }
}
