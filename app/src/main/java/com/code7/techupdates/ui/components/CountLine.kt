package com.code7.techupdates.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.meta

/** Monospace status line above a list; callers emphasise the number with an `onSurface` span. */
@Composable
fun CountLine(text: AnnotatedString) {
    Text(
        text = text,
        style = MaterialTheme.typography.meta,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
    )
}

@Preview
@Composable
private fun CountLinePreview() {
    Code7Theme { Surface { CountLine(AnnotatedString("2 results · last 7 days · sorted by points")) } }
}
