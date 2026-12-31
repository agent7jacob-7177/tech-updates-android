package com.code7.techupdates.ui

/** Navigation routes. */
object Routes {
    const val NEWS = "news"
    const val FOR_YOU = "foryou"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"

    /** Full screen, opened from Settings. */
    const val SOURCES = "settings/sources"

    /** Full screen, opened from Sources. */
    const val ADD_SOURCE = "settings/sources/add"
    const val ARG_ID = "id"

    /** Full screen, opened from Settings and from the "Edit" of the topic chips and the sidebar. */
    const val TOPICS = "settings/topics"

    /** Full screen, opened from Topics: a new topic, or with [ARG_ID] an own one to change. */
    const val EDIT_TOPIC = "settings/topics/edit?$ARG_ID={$ARG_ID}"
    const val STORY = "story/{$ARG_ID}"
    const val COMMENTS = "comments/{$ARG_ID}"

    /** In the reader's saved state: the ids it swipes between, copied from the list it was opened from. */
    const val KEY_ORDER = "order"

    /** In the reader's saved state: the article it shows, which a swipe makes another one than [ARG_ID]. */
    const val KEY_SHOWN = "shown"

    fun story(id: String) = "story/$id"

    fun comments(id: String) = "comments/$id"

    fun editTopic(id: String? = null) = EDIT_TOPIC.substringBefore('?') + if (id == null) "" else "?$ARG_ID=$id"
}
