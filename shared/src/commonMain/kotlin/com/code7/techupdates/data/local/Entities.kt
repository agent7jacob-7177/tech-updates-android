package com.code7.techupdates.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.code7.techupdates.domain.Story

/** A persisted copy of a story (JS `slim(h)`); the story id is the owning entity's key. */
data class StorySnapshot(
    val title: String,
    val url: String?,
    val author: String,
    val points: Int,
    @ColumnInfo(name = "num_comments") val numComments: Int,
    @ColumnInfo(name = "created_at") val createdAtEpochSec: Long,
    @ColumnInfo(name = "story_text") val storyText: String?,
) {
    fun toStory(id: String): Story = Story(id, title, url, author, points, numComments, createdAtEpochSec, storyText)

    companion object {
        /** JS `slim` keeps at most this many characters of `story_text`. */
        const val MAX_STORY_TEXT = 4000
    }
}

/** JS `slim(h)`. */
fun Story.toSnapshot(): StorySnapshot =
    StorySnapshot(
        title = title,
        url = url,
        author = author,
        points = points,
        numComments = numComments,
        createdAtEpochSec = createdAtEpochSec,
        storyText = storyText?.take(StorySnapshot.MAX_STORY_TEXT),
    )

/** JS `tu.lib.later[id] = { h, at }`. */
@Entity(tableName = "read_later")
data class LaterEntity(
    @PrimaryKey @ColumnInfo(name = "story_id") val storyId: String,
    @Embedded val story: StorySnapshot,
    @ColumnInfo(name = "saved_at") val savedAt: Long,
)

/** JS `tu.lib.read[id] = { h, at }`, plus how it was marked ([how] is a `ReadHow` id). */
@Entity(tableName = "read_history", indices = [Index("read_at")])
data class ReadEntity(
    @PrimaryKey @ColumnInfo(name = "story_id") val storyId: String,
    @Embedded val story: StorySnapshot,
    @ColumnInfo(name = "read_at") val readAt: Long,
    val how: String,
)

/** JS `tu.events[]` entry `{ k, h, at }`; unique per (kind, story id). [id] preserves insertion order. */
@Entity(
    tableName = "learner_events",
    indices = [Index(value = ["kind", "story_id"], unique = true), Index("at")],
)
data class LearnerEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    @ColumnInfo(name = "story_id") val storyId: String,
    @Embedded val story: StorySnapshot,
    val at: Long,
)

/** JS `tu.imp[id] = { n, h, at }`. */
@Entity(tableName = "impressions", indices = [Index("at")])
data class ImpressionEntity(
    @PrimaryKey @ColumnInfo(name = "story_id") val storyId: String,
    val count: Int,
    @Embedded val story: StorySnapshot,
    val at: Long,
)

/**
 * A reader copy of an article (Markdown from the Jina reader), keyed by the article URL.
 * [sizeBytes] is the UTF-8 size of [markdown], used for the cache's size cap.
 */
@Entity(tableName = "article_cache", indices = [Index("fetched_at")])
data class ArticleEntity(
    @PrimaryKey val url: String,
    val markdown: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Int,
)

/**
 * What the last look at an article page found (task 2106): [imageUrl] is its preview picture, or null when
 * the page definitely has none. [checkedAt] is epoch millis; the repository decides when a row is too old.
 */
@Entity(tableName = "article_images", indices = [Index("checked_at")])
data class ArticleImageEntity(
    @PrimaryKey @ColumnInfo(name = "page_url") val pageUrl: String,
    @ColumnInfo(name = "image_url") val imageUrl: String?,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
)

/** A comment the user hid or reported (task 1116, App Store guideline 1.2); Hacker News item ids are global. */
@Entity(tableName = "hidden_comments")
data class HiddenCommentEntity(
    @PrimaryKey @ColumnInfo(name = "comment_id") val commentId: Long,
    @ColumnInfo(name = "hidden_at") val hiddenAt: Long,
)

/** An author whose comments the user does not want to see (task 1116). */
@Entity(tableName = "blocked_authors")
data class BlockedAuthorEntity(
    @PrimaryKey val author: String,
    @ColumnInfo(name = "blocked_at") val blockedAt: Long,
)
