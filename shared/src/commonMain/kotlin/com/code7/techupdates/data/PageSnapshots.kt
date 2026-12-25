package com.code7.techupdates.data

import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The last page of each feed saved on the device, so the feed opens from it when there is no network,
 * even after the app was closed (a seam for fakes in tests).
 */
interface PageSnapshots {
    suspend fun load(query: FeedQuery): Page?

    suspend fun save(
        query: FeedQuery,
        page: Page,
    )

    /** Keeps nothing (tests that must not see pages saved by earlier runs). */
    object None : PageSnapshots {
        override suspend fun load(query: FeedQuery): Page? = null

        override suspend fun save(
            query: FeedQuery,
            page: Page,
        ) = Unit
    }
}

/**
 * [PageSnapshots] as one small JSON file per feed and topic in [dir]. Only the first page of a feed
 * without a search is kept (what the feed shows when it opens). File errors count as "nothing saved".
 */
class FilePageSnapshots(
    private val dir: Path,
) : PageSnapshots {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(query: FeedQuery): Page? {
        val file = fileFor(query) ?: return null
        return withContext(Dispatchers.IO) {
            try {
                if (SystemFileSystem.exists(
                        file,
                    )
                ) {
                    json.decodeFromString<PageSnapshotDto>(file.readText()).toPage()
                } else {
                    null
                }
            } catch (_: IOException) {
                null
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    override suspend fun save(
        query: FeedQuery,
        page: Page,
    ) {
        val file = fileFor(query) ?: return
        withContext(Dispatchers.IO) {
            try {
                SystemFileSystem.createDirectories(dir)
                val tmp = Path(dir, "${file.name}.tmp")
                tmp.writeText(json.encodeToString(PageSnapshotDto.serializer(), page.toDto()))
                try {
                    SystemFileSystem.atomicMove(tmp, file)
                } catch (e: IOException) {
                    SystemFileSystem.delete(tmp, mustExist = false)
                    throw e
                }
            } catch (_: IOException) {
                // Not saved: the next successful load tries again.
            }
        }
    }

    private fun fileFor(query: FeedQuery): Path? {
        if (query.query.isNotEmpty() || query.page != 0) return null
        val topic = query.topicId.ifEmpty { "all" }.replace(UnsafeChars, "_")
        return Path(dir, "${query.feed.name.lowercase()}_$topic.json")
    }

    private fun Path.readText(): String = SystemFileSystem.source(this).buffered().use { it.readString() }

    private fun Path.writeText(text: String) = SystemFileSystem.sink(this).buffered().use { it.writeString(text) }

    private companion object {
        val UnsafeChars = Regex("[^A-Za-z0-9_-]")
    }
}

@Serializable
private data class PageSnapshotDto(
    val stories: List<StorySnapshotDto>,
    val nbPages: Int,
    val fetchedAtEpochSec: Long,
)

@Serializable
private data class StorySnapshotDto(
    val id: String,
    val title: String,
    val url: String? = null,
    val author: String,
    val points: Int,
    val numComments: Int,
    val createdAtEpochSec: Long,
    val storyText: String? = null,
    val sourceId: String = Source.HN_ID,
)

private fun Page.toDto() =
    PageSnapshotDto(
        stories =
            stories.map {
                StorySnapshotDto(
                    it.id,
                    it.title,
                    it.url,
                    it.author,
                    it.points,
                    it.numComments,
                    it.createdAtEpochSec,
                    it.storyText,
                    it.sourceId,
                )
            },
        nbPages = nbPages,
        fetchedAtEpochSec = fetchedAtEpochSec,
    )

private fun PageSnapshotDto.toPage() =
    Page(
        stories =
            stories.map {
                Story(
                    it.id,
                    it.title,
                    it.url,
                    it.author,
                    it.points,
                    it.numComments,
                    it.createdAtEpochSec,
                    it.storyText,
                    it.sourceId,
                )
            },
        page = 0,
        nbPages = nbPages,
        fetchedAtEpochSec = fetchedAtEpochSec,
    )
