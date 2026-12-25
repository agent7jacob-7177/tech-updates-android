package com.code7.techupdates.domain

/** A story: a Hacker News search hit, or a feed entry (no points or comments; see [feedStoryId]). */
data class Story(
    val id: String,
    val title: String,
    val url: String?,
    val author: String,
    val points: Int,
    val numComments: Int,
    val createdAtEpochSec: Long,
    val storyText: String?,
    val sourceId: String = Source.HN_ID,
)

/** A node of a Hacker News comment tree (`/items/{id}`). [text] is HTML; null for deleted comments. */
data class Comment(
    val id: Long,
    val author: String?,
    val text: String?,
    val createdAtEpochSec: Long,
    val children: List<Comment>,
)
