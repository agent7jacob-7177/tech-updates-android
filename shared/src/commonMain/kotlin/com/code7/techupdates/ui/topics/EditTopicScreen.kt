package com.code7.techupdates.ui.topics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.topics_add
import com.code7.techupdates.resources.topics_edit_title
import com.code7.techupdates.ui.sources.SourcesTopBar

/** "Add a topic" or "Edit topic": so far only the title; the form is a task of its own. */
@Composable
fun EditTopicScreen(
    isNew: Boolean,
    onBack: () -> Unit,
) {
    val title = if (isNew) Res.string.topics_add else Res.string.topics_edit_title
    Scaffold(topBar = { SourcesTopBar(onBack, title) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).testTag("topic-editor"))
    }
}
