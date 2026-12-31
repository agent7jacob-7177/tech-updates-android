package com.code7.techupdates.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.KeywordMatch
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.domain.TopicLimits
import com.code7.techupdates.domain.cleanKeywords
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** How [TopicSettings.add] and [TopicSettings.update] ended. */
enum class TopicSaveResult { SAVED, NAME_TAKEN, LIMIT_REACHED, INVALID }

/** The topics the user shows, hides, orders and adds (docs/TOPICS_PLAN.md; a seam for fakes in tests). */
interface TopicSettings {
    /** All topics, shown and hidden, in the user's order, without "All". */
    val topics: Flow<List<FeedTopic>>

    suspend fun setVisible(
        id: String,
        visible: Boolean,
    )

    /** Puts the topic at [toIndex] of [topics]; an index past an end means that end. */
    suspend fun move(
        id: String,
        toIndex: Int,
    )

    suspend fun add(
        name: String,
        keywords: List<String>,
    ): TopicSaveResult

    /** Changes an own topic; [TopicSaveResult.INVALID] also when there is no own topic [id]. */
    suspend fun update(
        id: String,
        name: String,
        keywords: List<String>,
    ): TopicSaveResult

    /** Removes an own topic; built-in ones can only be hidden. */
    suspend fun delete(id: String)

    /** The built-in order with all of them shown; own topics stay, shown, after them. */
    suspend fun reset()
}

/** [TopicSettings] as one JSON text in the settings [DataStore], beside the selected topic. */
@Suppress("TooManyFunctions") // one per action of the interface
class DataStoreTopicSettings(
    private val dataStore: DataStore<Preferences>,
    private val newId: () -> String = ::randomOwnId,
) : TopicSettings {
    override val topics: Flow<List<FeedTopic>> =
        dataStore.data
            .map { TopicsText.decode(it[TopicsText.KEY]) }
            .distinctUntilChanged()

    override suspend fun setVisible(
        id: String,
        visible: Boolean,
    ) = change { topics -> topics.map { if (it.id == id) it.copy(visible = visible) else it } }

    override suspend fun move(
        id: String,
        toIndex: Int,
    ) = change { topics ->
        val topic = topics.firstOrNull { it.id == id } ?: return@change topics
        val others = topics - topic
        others.toMutableList().apply { add(toIndex.coerceIn(0, others.size), topic) }
    }

    override suspend fun add(
        name: String,
        keywords: List<String>,
    ): TopicSaveResult = save(id = null, name, keywords)

    override suspend fun update(
        id: String,
        name: String,
        keywords: List<String>,
    ): TopicSaveResult = save(id, name, keywords)

    override suspend fun delete(id: String) =
        change { topics -> topics.filterNot { it.id == id && it.builtIn == null } }

    override suspend fun reset() =
        change { topics -> FeedTopic.Defaults + topics.filter { it.builtIn == null }.map { it.copy(visible = true) } }

    /** Adds a topic ([id] null) or changes one. */
    private suspend fun save(
        id: String?,
        name: String,
        keywords: List<String>,
    ): TopicSaveResult {
        val cleanName = KeywordMatch.collapseSpaces(name)
        val words = cleanKeywords(keywords)
        var result = TopicSaveResult.INVALID
        dataStore.edit { prefs ->
            val topics = TopicsText.decode(prefs[TopicsText.KEY])
            val own = topics.filter { it.builtIn == null }
            result =
                when {
                    !isValid(cleanName, words) || (id != null && own.none { it.id == id }) -> TopicSaveResult.INVALID
                    id == null && own.size >= TopicLimits.MAX_OWN_TOPICS -> TopicSaveResult.LIMIT_REACHED
                    isTaken(cleanName, own.filterNot { it.id == id }) -> TopicSaveResult.NAME_TAKEN
                    else -> TopicSaveResult.SAVED
                }
            if (result != TopicSaveResult.SAVED) return@edit
            val changed =
                if (id == null) {
                    var fresh = newId()
                    while (topics.any { it.id == fresh }) fresh = newId()
                    topics + FeedTopic(fresh, null, cleanName, words, visible = true, addedIndex = own.size)
                } else {
                    topics.map { if (it.id == id) it.copy(name = cleanName, keywords = words) else it }
                }
            prefs[TopicsText.KEY] = TopicsText.encode(changed)
        }
        return result
    }

    private fun isValid(
        name: String,
        keywords: List<String>,
    ): Boolean =
        name.length in 1..TopicLimits.MAX_NAME_LENGTH &&
            keywords.size in 1..TopicLimits.MAX_KEYWORDS &&
            keywords.all { it.length <= TopicLimits.MAX_KEYWORD_LENGTH } &&
            keywords.sumOf { it.length } <= TopicLimits.MAX_KEYWORDS_LENGTH

    private fun isTaken(
        name: String,
        otherOwn: List<FeedTopic>,
    ): Boolean {
        val builtIn = Topic.entries.flatMap { listOf(it.label, it.tag) }
        return (builtIn + otherOwn.map { it.label }).any { it.equals(name, ignoreCase = true) }
    }

    private suspend fun change(transform: (List<FeedTopic>) -> List<FeedTopic>) {
        dataStore.edit { prefs -> prefs.write(transform(TopicsText.decode(prefs[TopicsText.KEY]))) }
    }

    /** Also forgets the selected topic when it is now hidden or gone, so that the lists go back to "All". */
    private fun MutablePreferences.write(topics: List<FeedTopic>) {
        this[TopicsText.KEY] = TopicsText.encode(topics)
        val selected = this[TopicsText.SELECTED_KEY]
        if (selected != null && topics.none { it.id == selected && it.visible }) remove(TopicsText.SELECTED_KEY)
    }

    private companion object {
        fun randomOwnId(): String =
            TopicsText.OWN_PREFIX +
                Random
                    .nextInt()
                    .toUInt()
                    .toString(radix = 16)
                    .padStart(TopicsText.OWN_DIGITS, '0')
    }
}

/** The stored form of the topics. Also read by the settings store, for the selected topic. */
internal object TopicsText {
    const val OWN_PREFIX = "own-"
    const val OWN_DIGITS = 8
    val KEY = stringPreferencesKey("topics")
    val SELECTED_KEY = stringPreferencesKey("topic")
    private val OwnId = Regex("$OWN_PREFIX[0-9a-f]{$OWN_DIGITS}")
    private val json = Json { ignoreUnknownKeys = true }

    fun isOwnId(id: String): Boolean = OwnId.matches(id)

    /**
     * Unknown built-ins and unusable entries are dropped, missing built-ins added at the end; no or unreadable text
     * is the defaults.
     */
    fun decode(text: String?): List<FeedTopic> {
        val stored = read(text).distinctBy { it.id }
        val added = stored.filter { isOwnId(it.id) }.sortedBy { it.added }.map { it.id }
        val known =
            stored.mapNotNull { entry ->
                val builtIn = Topic.byId(entry.id)?.takeIf { it != Topic.ALL }
                when {
                    builtIn != null -> {
                        FeedTopic.builtIn(builtIn, entry.visible)
                    }

                    isOwnId(entry.id) && !entry.name.isNullOrBlank() && entry.keywords.isNotEmpty() -> {
                        FeedTopic(entry.id, null, entry.name, entry.keywords, entry.visible)
                    }

                    else -> {
                        null
                    }
                }
            }
        val ownIds = added.filter { id -> known.any { it.id == id } }
        val numbered = known.map { if (it.builtIn == null) it.copy(addedIndex = ownIds.indexOf(it.id)) else it }
        return numbered + FeedTopic.Defaults.filter { default -> numbered.none { it.id == default.id } }
    }

    fun encode(topics: List<FeedTopic>): String {
        val entries =
            topics.map { StoredTopic(it.id, it.visible, it.name, it.keywords, it.addedIndex ?: 0) }
        return json.encodeToString(StoredTopics.serializer(), StoredTopics(entries))
    }

    private fun read(text: String?): List<StoredTopic> =
        if (text == null) {
            emptyList()
        } else {
            try {
                json.decodeFromString(StoredTopics.serializer(), text).topics
            } catch (_: SerializationException) {
                emptyList()
            } catch (_: IllegalArgumentException) {
                emptyList()
            }
        }
}

@Serializable
private data class StoredTopics(
    val topics: List<StoredTopic>,
)

@Serializable
private data class StoredTopic(
    val id: String,
    val visible: Boolean = true,
    val name: String? = null,
    val keywords: List<String> = emptyList(),
    val added: Int = 0,
)
