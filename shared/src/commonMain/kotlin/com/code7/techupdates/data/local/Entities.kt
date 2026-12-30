package com.code7.techupdates.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.code7.techupdates.domain.Source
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
    /** `Story.sourceId`; rows saved before version 5 are all Hacker News. */
    @ColumnInfo(name = "source_id", defaultValue = Source.HN_ID) val sourceId: String,
) {
    fun toStory(id: String): Story =
        Story(id, title, url, author, points, numComments, createdAtEpochSec, storyText, sourceId)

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
        sourceId = sourceId,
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
    /**
     * False for copies that may be whole pages (task 3194): saved before menus were cut off, or while the reader
     * service gave no answer to the article-only request.
     */
    @ColumnInfo(name = "menus_checked", defaultValue = "0") val menusChecked: Boolean = false,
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

/**
 * What the device keeps about a source (docs/SOURCES_PLAN.md). A starter has a row only once it was switched,
 * removed or checked, and takes its name and addresses from the catalogue. Times are epoch seconds.
 */
@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "site_url") val siteUrl: String,
    @ColumnInfo(name = "feed_url") val feedUrl: String,
    /** A `SourceKind` name. */
    val kind: String,
    val enabled: Boolean,
    @ColumnInfo(name = "added_at") val addedAt: Long,
    /** The feed's `ETag`, sent back so an unchanged feed is not downloaded again. */
    val etag: String? = null,
    @ColumnInfo(name = "last_modified") val lastModified: String? = null,
    @ColumnInfo(name = "last_attempt_at") val lastAttemptAt: Long? = null,
    @ColumnInfo(name = "last_success_at") val lastSuccessAt: Long? = null,
    /** The site is left alone until then (`Retry-After`). */
    @ColumnInfo(name = "retry_after_until") val retryAfterUntil: Long? = null,
    /** The user removed it. Only bundled sources keep a row then; a removed added site's row is deleted. */
    @ColumnInfo(defaultValue = "0") val removed: Boolean = false,
    /** Whether its stories load in the reader; null while not checked. */
    @ColumnInfo(name = "reads_in_app") val readsInApp: Boolean? = null,
)

/** A stored feed story. [publishedAt] is epoch seconds. */
@Entity(tableName = "feed_items", indices = [Index("source_id")])
data class FeedItemEntity(
    @PrimaryKey @ColumnInfo(name = "story_id") val storyId: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    val title: String,
    val url: String,
    val author: String,
    @ColumnInfo(name = "published_at") val publishedAt: Long,
)

/** A site the user hid from the Hacker News lists. [hiddenAt] is epoch seconds. */
@Entity(tableName = "hidden_sites")
data class HiddenSiteEntity(
    @PrimaryKey val domain: String,
    @ColumnInfo(name = "hidden_at") val hiddenAt: Long,
)
