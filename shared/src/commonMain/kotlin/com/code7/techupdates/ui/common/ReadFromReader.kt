package com.code7.techupdates.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.code7.techupdates.data.ReadReceipt

/**
 * A story the reader marked read on its way out (pulled up past the end, #333), handed to the list it
 * went back to. [show] puts up that list's "Marked as read" snackbar with Undo; [onShown] clears it so
 * it is shown once.
 */
@Composable
internal fun ReadFromReaderEffect(
    receipt: ReadReceipt?,
    onShown: () -> Unit,
    show: (ReadReceipt) -> Unit,
) {
    val currentShow by rememberUpdatedState(show)
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(receipt) {
        if (receipt != null) {
            currentShow(receipt)
            currentOnShown()
        }
    }
}
