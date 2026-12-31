package com.code7.techupdates.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.code7.techupdates.data.local.SettingsStore
import com.code7.techupdates.domain.FeedTopic
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TopicSettingsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val builtIn = listOf("AI", "ML", "Security", "Programming", "Hardware", "Space", "Startups")

    private fun TestScope.newStore() =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile("settings.preferences_pb") }

    private suspend fun TopicSettings.ids() = topics.first().map { it.id }

    private suspend fun TopicSettings.own() = topics.first().filter { it.builtIn == null }

    private suspend fun DataStore<Preferences>.stored(text: String) = edit { it[stringPreferencesKey("topics")] = text }

    private fun test(block: suspend TestScope.(DataStore<Preferences>, TopicSettings) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val store = newStore()
            block(store, DataStoreTopicSettings(store))
        }

    @Test
    fun aNewInstallHasTheBuiltInTopicsShown() =
        test { _, settings ->
            assertEquals(FeedTopic.Defaults, settings.topics.first())
            assertEquals(builtIn, settings.ids())
            assertTrue(settings.topics.first().all { it.visible })
        }

    @Test
    fun addsATopicAtTheEndWithItsOwnId() =
        test { store, settings ->
            assertEquals(TopicSaveResult.SAVED, settings.add("  Robotics ", listOf(" Robot", "robot", "arm")))
            val topic = settings.own().single()
            assertTrue(topic.id, Regex("own-[0-9a-f]{8}").matches(topic.id))
            assertEquals("Robotics", topic.name)
            assertEquals(listOf("Robot", "arm"), topic.keywords)
            assertEquals(builtIn + topic.id, DataStoreTopicSettings(store).ids())
        }

    @Test
    fun limits() =
        test { _, settings ->
            val long = "k".repeat(41)
            val invalid =
                listOf(
                    "" to listOf("a"),
                    "n".repeat(25) to listOf("a"),
                    "Name" to listOf(" "),
                    "Name" to (1..9).map { "k$it" },
                    "Name" to listOf(long),
                    "Name" to (1..5).map { "$it".padEnd(33, 'k') },
                )
            for ((name, keywords) in invalid) {
                assertEquals("$name $keywords", TopicSaveResult.INVALID, settings.add(name, keywords))
            }
            assertEquals(TopicSaveResult.SAVED, settings.add("n".repeat(24), (1..4).map { "$it".padEnd(40, 'k') }))
            assertEquals(TopicSaveResult.SAVED, settings.add("Eight", (1..8).map { "k$it" }))
            repeat(10) { assertEquals(TopicSaveResult.SAVED, settings.add("Topic $it", listOf("a"))) }
            assertEquals(TopicSaveResult.LIMIT_REACHED, settings.add("One more", listOf("a")))
            assertEquals(12, settings.own().size)
            val first = settings.own().first()
            assertEquals(TopicSaveResult.SAVED, settings.update(first.id, "Renamed", listOf("b")))
        }

    @Test
    fun aNameInUseIsRefused() =
        test { _, settings ->
            for (name in listOf("ai", "Machine learning", "ml", "all")) {
                assertEquals(name, TopicSaveResult.NAME_TAKEN, settings.add(name, listOf("a")))
            }
            assertEquals(TopicSaveResult.SAVED, settings.add("Robotics", listOf("a")))
            assertEquals(TopicSaveResult.NAME_TAKEN, settings.add("ROBOTICS", listOf("b")))
            assertEquals(TopicSaveResult.SAVED, settings.add("Cars", listOf("car")))
            val (robots, cars) = settings.own()
            assertEquals(TopicSaveResult.NAME_TAKEN, settings.update(cars.id, "robotics", listOf("b")))
            assertEquals(TopicSaveResult.SAVED, settings.update(robots.id, "ROBOTICS", listOf("b")))
            assertEquals(TopicSaveResult.INVALID, settings.update("AI", "Other", listOf("b")))
            assertEquals(TopicSaveResult.INVALID, settings.update("own-ffffffff", "Other", listOf("b")))
        }

    @Test
    fun movesWithinBounds() =
        test { _, settings ->
            settings.move("Space", 0)
            assertEquals("Space", settings.ids().first())
            settings.move("Space", 99)
            assertEquals(builtIn - "Space" + "Space", settings.ids())
            settings.move("Space", -5)
            assertEquals(listOf("Space") + (builtIn - "Space"), settings.ids())
            settings.move("nope", 0)
            assertEquals(listOf("Space") + (builtIn - "Space"), settings.ids())
        }

    @Test
    fun resetRestoresTheBuiltInsAndKeepsOwnTopics() =
        test { _, settings ->
            settings.add("Robotics", listOf("robot"))
            settings.add("Cars", listOf("car"))
            val (robots, cars) = settings.own()
            settings.move(cars.id, 0)
            settings.move(robots.id, 3)
            settings.move("Space", 0)
            settings.setVisible("AI", false)
            settings.setVisible(robots.id, false)
            settings.reset()
            assertEquals(builtIn + cars.id + robots.id, settings.ids())
            assertTrue(settings.topics.first().all { it.visible })
            assertEquals(listOf(1, 0), settings.own().map { it.addedIndex })
        }

    @Test
    fun deletesOwnTopicsOnly() =
        test { _, settings ->
            settings.add("Robotics", listOf("robot"))
            settings.add("Cars", listOf("car"))
            val (robots, cars) = settings.own()
            settings.delete("AI")
            settings.delete(robots.id)
            assertEquals(builtIn + cars.id, settings.ids())
            // The colour goes by this number: the topics that stay keep theirs, and the next one takes a new one.
            assertEquals(1, settings.own().single().addedIndex)
            settings.add("Boats", listOf("boat"))
            assertEquals(listOf(1, 2), settings.own().map { it.addedIndex })
        }

    @Test
    fun brokenTextMeansTheDefaults() =
        test { store, settings ->
            for (text in listOf("", "{", "[]", "null", """{"topics":3}""", """{"topics":[{"visible":true}]}""")) {
                store.stored(text)
                assertEquals(text, FeedTopic.Defaults, settings.topics.first())
            }
            settings.setVisible("AI", false)
            assertEquals(
                false,
                settings.topics
                    .first()
                    .first()
                    .visible,
            )
        }

    @Test
    fun olderTextIsCompleted() =
        test { store, settings ->
            store.stored(
                """{"topics":[{"id":"Space","visible":false},{"id":"Gone"},{"id":"own-0000000a","name":"Cars",""" +
                    """"keywords":["car"],"extra":1},{"id":"own-0000000b"},{"id":"Space"}],"version":0}""",
            )
            assertEquals(listOf("Space", "own-0000000a") + (builtIn - "Space"), settings.ids())
            assertEquals(
                false,
                settings.topics
                    .first()
                    .first()
                    .visible,
            )
            assertEquals(true, settings.own().single().visible)
        }

    @Test
    fun theSelectedTopicGoesBackToAllWhenHiddenOrDeleted() =
        test { store, settings ->
            val selection = SettingsStore(store)
            settings.add("Robotics", listOf("robot"))
            val own = settings.own().single().id
            selection.setSelectedTopic(own)
            assertEquals(own, selection.selectedTopic.first())
            settings.setVisible(own, false)
            assertEquals("", selection.selectedTopic.first())
            // Shown again, it does not come back by itself.
            settings.setVisible(own, true)
            assertEquals("", selection.selectedTopic.first())
            selection.setSelectedTopic(own)
            settings.delete(own)
            assertEquals("", selection.selectedTopic.first())
            selection.setSelectedTopic("AI")
            settings.setVisible("AI", false)
            assertEquals("", selection.selectedTopic.first())
            // Chosen while hidden or gone.
            selection.setSelectedTopic("AI")
            assertEquals("", selection.selectedTopic.first())
            selection.setSelectedTopic("own-ffffffff")
            assertEquals("", selection.selectedTopic.first())
        }
}
