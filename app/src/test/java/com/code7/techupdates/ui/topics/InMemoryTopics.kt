package com.code7.techupdates.ui.topics

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.code7.techupdates.data.DataStoreTopicSettings
import kotlinx.coroutines.flow.MutableStateFlow

private class InMemoryPreferences : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

/** The real topic rules over preferences in memory, with own ids that count up. */
fun inMemoryTopics(): DataStoreTopicSettings {
    var next = 0
    return DataStoreTopicSettings(InMemoryPreferences()) { "own-" + (next++).toString().padStart(8, '0') }
}
