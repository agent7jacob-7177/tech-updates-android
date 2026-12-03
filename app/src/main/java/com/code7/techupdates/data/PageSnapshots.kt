package com.code7.techupdates.data

import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.Story
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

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
    private val dir: File,
) : PageSnapshots {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(query: FeedQuery): Page? {
        val file = fileFor(query) ?: return null
        return withContext(Dispatchers.IO) {
            try {
                if (file.exists()) json.decodeFromString<PageSnapshotDto>(file.readText()).toPage() else null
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
                dir.mkdirs()
                val tmp = File(dir, "${file.name}.tmp")
                tmp.writeText(json.encodeToString(PageSnapshotDto.serializer(), page.toDto()))
                if (!tmp.renameTo(file)) tmp.delete()
            } catch (_: IOException) {
                // Not saved: the next successful load tries again.
            }
        }
    }

    private fun fileFor(query: FeedQuery): File? {
        if (query.query.isNotEmpty() || query.page != 0) return null
        val topic = query.topicId.ifEmpty { "all" }.replace(UnsafeChars, "_")
        return File(dir, "${query.feed.name.lowercase()}_$topic.json")
    }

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
                )
            },
        nbPages = nbPages,
        fetchedAtEpochSec = fetchedAtEpochSec,
    )

private fun PageSnapshotDto.toPage() =
    Page(
        stories =
            stories.map {
                Story(it.id, it.title, it.url, it.author, it.points, it.numComments, it.createdAtEpochSec, it.storyText)
            },
        page = 0,
        nbPages = nbPages,
        fetchedAtEpochSec = fetchedAtEpochSec,
    )
