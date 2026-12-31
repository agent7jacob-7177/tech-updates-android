package com.code7.techupdates.domain

/**
 * A topic as the user arranged it (docs/TOPICS_PLAN.md): one of the built-in ones ([builtIn]) or an own one with a
 * [name] and [keywords]. "All" is not one of these: it is always first and cannot be hidden.
 */
data class FeedTopic(
    /** [Topic.id] of a built-in topic, `own-` and 8 hex digits for an own one. */
    val id: String,
    val builtIn: Topic?,
    val name: String?,
    val keywords: List<String>,
    val visible: Boolean,
    /** For an own topic its place among the own ones in the order they were added (they take turns in two colours). */
    val addedIndex: Int? = null,
) {
    /** The name on chips and rows. */
    val label: String get() = builtIn?.label ?: name.orEmpty()

    /** The short name on story cards. */
    val tag: String get() = builtIn?.tag ?: name.orEmpty()

    /** Built-in topics keep their matcher; own ones look for their keywords ([KeywordMatch]). */
    fun matches(title: String): Boolean =
        if (builtIn != null) {
            builtIn.match?.containsMatchIn(title) != false
        } else {
            KeywordMatch.matchesAny(title, keywords)
        }

    companion object {
        fun builtIn(
            topic: Topic,
            visible: Boolean,
        ) = FeedTopic(topic.id, topic, name = null, keywords = emptyList(), visible = visible)

        /** The built-in topics as a new install has them. */
        val Defaults: List<FeedTopic> = Topic.entries.filter { it != Topic.ALL }.map { builtIn(it, visible = true) }
    }
}

/** The tag of a story (rule 6): the first shown topic, in the user's order, that matches [title], or null. */
fun tagTopic(
    title: String,
    topics: List<FeedTopic>,
): FeedTopic? = topics.firstOrNull { it.visible && it.matches(title) }

/** Limits of own topics (rule 3). */
object TopicLimits {
    const val MAX_OWN_TOPICS = 12
    const val MAX_NAME_LENGTH = 24
    const val MAX_KEYWORDS = 8
    const val MAX_KEYWORD_LENGTH = 40
    const val MAX_KEYWORDS_LENGTH = 160
}

/** Keywords as they are kept: trimmed, without empty ones and without repeats that differ only in case. */
fun cleanKeywords(keywords: List<String>): List<String> =
    keywords
        .map(KeywordMatch::collapseSpaces)
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
