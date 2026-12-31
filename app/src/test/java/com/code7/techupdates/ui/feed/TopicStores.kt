package com.code7.techupdates.ui.feed

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.code7.techupdates.data.DataStoreTopicSettings
import com.code7.techupdates.data.local.SettingsStore
import com.code7.techupdates.domain.FeedTopic
import kotlinx.coroutines.flow.MutableStateFlow

/** The real settings and topics stores over preferences in memory; a second view model on them is a restart. */
class TopicStores {
    private val preferences =
        object : DataStore<Preferences> {
            override val data = MutableStateFlow(emptyPreferences())

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                transform(data.value).also { data.value = it }
        }
    private var added = 0
    val settings = SettingsStore(preferences)
    val topics = DataStoreTopicSettings(preferences, newId = { "own-0000000${added++}" })
}

/** An own topic as the store makes the first one. */
val Robotics = FeedTopic("own-00000000", null, "Robotics", listOf("robot"), visible = true, addedIndex = 0)
