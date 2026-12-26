package com.code7.techupdates.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.serviceLoaderEnabled
import com.code7.techupdates.AppContainer
import com.code7.techupdates.TechUpdatesApp
import com.code7.techupdates.androidAppContainer
import com.code7.techupdates.data.NetworkStatus
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.PageImageApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.domain.Story
import com.code7.techupdates.work.PrefetchScheduler
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okio.Buffer
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Collections

/** One invented story of `docs/play/demo/stories.json`. */
class DemoStory(
    val story: Story,
    /** Whether the page has a preview picture (`images/<id>.jpg`). */
    val hasPicture: Boolean,
) {
    val site: String? = story.url?.removePrefix("https://")?.substringBefore('/')
}

/**
 * The invented world of the store screenshots (task 2110): stories, article and comments read from the test
 * assets (`docs/play/demo`), canned HTTP for the three APIs, and a Coil fetcher for the pictures and icons.
 * Everything else that is asked for is recorded in [violations], which fails the test, so nothing real can get in.
 */
class DemoWorld(
    private val context: Context,
    nowEpochSec: Long,
) {
    private val json = Json { ignoreUnknownKeys = true }
    val violations: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val stories: List<DemoStory>
    private val article = text("article.md")
    private val comments: JsonObject = json.parseToJsonElement(text("comments.json")).jsonObject
    private val nowSec = nowEpochSec

    init {
        val list = json.parseToJsonElement(text("stories.json")).jsonObject["stories"]!!.jsonArray
        stories =
            list.map {
                val o = it.jsonObject
                val id = o["id"]!!.jsonPrimitive.content
                DemoStory(
                    Story(
                        id = id,
                        title = o["title"]!!.jsonPrimitive.content,
                        url = o["url"]!!.jsonPrimitive.content.ifEmpty { null },
                        author = o["author"]!!.jsonPrimitive.content,
                        points = o["points"]!!.jsonPrimitive.int,
                        numComments = o["comments"]!!.jsonPrimitive.int,
                        createdAtEpochSec = nowEpochSec - o["hoursAgo"]!!.jsonPrimitive.int * SECONDS_PER_HOUR,
                        storyText = null,
                    ),
                    hasPicture = "art" in o,
                )
            }
    }

    fun byId(id: String): DemoStory = stories.first { it.story.id == id }

    private fun text(name: String): String =
        context.assets
            .open(name)
            .bufferedReader()
            .use { it.readText() }

    private fun bytes(name: String): ByteArray = context.assets.open(name).use { it.readBytes() }

    private fun violation(what: String) {
        violations += what
    }

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private fun hnEngine() =
        MockEngine { request ->
            val path = request.url.encodedPath.removePrefix("/api/v1/")
            when {
                request.url.host != "hn.algolia.com" -> {
                    violation("HN: ${request.url}")
                    respondError(HttpStatusCode.NotFound)
                }

                path == "search" || path == "search_by_date" -> {
                    val query = request.url.parameters["query"].orEmpty()
                    respond(searchJson(path, query).toString(), headers = jsonHeaders)
                }

                path == "items/$COMMENTED_ID" -> {
                    respond(itemJson().toString(), headers = jsonHeaders)
                }

                else -> {
                    violation("HN: ${request.url}")
                    respondError(HttpStatusCode.NotFound)
                }
            }
        }

    /** The stories whose titles hold every word of [query] (the request's query and topic), newest first for by_date. */
    private fun searchJson(
        endpoint: String,
        query: String,
    ): JsonObject {
        val words = query.lowercase().split(' ').filter { it.isNotEmpty() }
        val hits =
            stories
                .map { it.story }
                .filter { s -> words.all { it in s.title.lowercase() } }
                .let { if (endpoint == "search_by_date") it.sortedByDescending(Story::createdAtEpochSec) else it }
        return buildJsonObject {
            put("page", 0)
            put("nbPages", 1)
            put(
                "hits",
                JsonArray(
                    hits.map { s ->
                        buildJsonObject {
                            put("objectID", s.id)
                            put("title", s.title)
                            s.url?.let { put("url", it) }
                            put("author", s.author)
                            put("points", s.points)
                            put("num_comments", s.numComments)
                            put("created_at_i", s.createdAtEpochSec)
                        }
                    },
                ),
            )
        }
    }

    private fun itemJson(): JsonObject {
        val s = byId(COMMENTED_ID.toString()).story
        return buildJsonObject {
            put("id", COMMENTED_ID)
            put("type", "story")
            put("author", s.author)
            put("title", s.title)
            put("url", s.url)
            put("points", s.points)
            put("created_at_i", s.createdAtEpochSec)
            put("children", JsonArray(comments["comments"]!!.jsonArray.map(::commentJson)))
        }
    }

    private fun commentJson(node: JsonElement): JsonObject {
        val o = node.jsonObject
        return buildJsonObject {
            put("id", o["id"]!!.jsonPrimitive.content.toLong())
            put("type", "comment")
            put("author", o["author"]!!.jsonPrimitive.content)
            put("text", o["text"]!!.jsonPrimitive.content)
            put("created_at_i", nowSec - o["hoursAgo"]!!.jsonPrimitive.int * SECONDS_PER_HOUR)
            put("children", JsonArray(o["children"]!!.jsonArray.map(::commentJson)))
        }
    }

    private fun readerEngine() =
        MockEngine { request ->
            val url = request.url.toString().removePrefix(ReaderApi.BASE_URL)
            if (url == byId(COMMENTED_ID.toString()).story.url) {
                respond("Title: demo\n\n${ReaderApi.MARKER}\n$article")
            } else {
                violation("Reader: ${request.url}")
                respondError(HttpStatusCode.NotFound)
            }
        }

    private fun pageImageEngine() =
        MockEngine { request ->
            val page = stories.firstOrNull { it.story.url == request.url.toString() }
            if (page == null) {
                violation("Page: ${request.url}")
                respondError(HttpStatusCode.NotFound)
            } else {
                val picture =
                    if (page.hasPicture) {
                        "<meta property=\"og:image\" content=\"${pictureUrl(
                            page,
                        )}\">"
                    } else {
                        ""
                    }
                respond(
                    "<!doctype html><html><head><title>demo</title>$picture</head><body></body></html>",
                    headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8"),
                )
            }
        }

    private fun pictureUrl(page: DemoStory) = "https://${page.site}/${page.story.id}.jpg"

    /** Serves the pictures and icons to Coil; anything else is a violation and fails to load. */
    private inner class DemoFetcher(
        private val uri: Uri,
        private val options: Options,
    ) : Fetcher {
        override suspend fun fetch(): FetchResult {
            val host = uri.authority.orEmpty()
            val path = uri.path.orEmpty()
            val picture = stories.firstOrNull { it.hasPicture && pictureUrl(it) == uri.toString() }
            val data: Pair<ByteArray, String> =
                when {
                    picture != null -> {
                        bytes("images/${picture.story.id}.jpg") to "image/jpeg"
                    }

                    host == "icons.duckduckgo.com" && path.startsWith("/ip3/") && path.endsWith(".ico") -> {
                        iconPng(path.removePrefix("/ip3/").removeSuffix(".ico")) to "image/png"
                    }

                    else -> {
                        violation("Image: $uri")
                        throw IOException("not part of the invented world: $uri")
                    }
                }
            return SourceFetchResult(
                source = ImageSource(Buffer().write(data.first), options.fileSystem),
                mimeType = data.second,
                dataSource = DataSource.NETWORK,
            )
        }
    }

    private val fetcherFactory =
        Fetcher.Factory<Uri> { data, options, _ ->
            if (data.scheme == "https") DemoFetcher(data, options) else null
        }

    /** A Coil loader that only knows this world (no network fetcher). */
    fun imageLoader(): ImageLoader =
        ImageLoader
            .Builder(InstrumentationRegistry.getInstrumentation().targetContext)
            .serviceLoaderEnabled(false)
            .components { add(fetcherFactory) }
            .build()

    /** A rounded square in a colour per site with the site's first letter. */
    private fun iconPng(domain: String): ByteArray {
        val size = ICON_SIZE
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val hue = (domain.hashCode().mod(HUES)) * (DEGREES / HUES)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.HSVToColor(floatArrayOf(hue.toFloat(), ICON_SATURATION, ICON_VALUE))
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), size * CORNER, size * CORNER, paint)
        paint.color = Color.WHITE
        paint.textSize = size * LETTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        val baseline = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(domain.first().uppercase(), size / 2f, baseline, paint)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private val network =
        object : NetworkStatus {
            override val unmetered: Flow<Boolean> = flowOf(true)
        }

    /** Installs the invented world as the app's container; the database is in memory. */
    fun install(): Installed {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as TechUpdatesApp
        val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val container: AppContainer =
            androidAppContainer(
                context = app,
                createHnApi = { HnApi(hnEngine()) },
                createReaderApi = { ReaderApi(readerEngine()) },
                createPageImageApi = { PageImageApi(pageImageEngine()) },
                createDatabase = { database },
                createSettingsDataStore = { FakeAppRule.InMemoryPreferences() },
                createPageSnapshots = { PageSnapshots.None },
                createFeedApi = { NoFeeds },
                createPrefetchScheduler = { PrefetchScheduler {} },
                createNetworkStatus = { network },
            )
        app.container = container
        return Installed(container, database)
    }

    class Installed(
        val container: AppContainer,
        val database: AppDatabase,
    )

    companion object {
        /** The story with the article and the comments. */
        const val COMMENTED_ID = 9001L
        private const val SECONDS_PER_HOUR = 3600L
        private const val ICON_SIZE = 64
        private const val HUES = 12
        private const val DEGREES = 360
        private const val ICON_SATURATION = 0.6f
        private const val ICON_VALUE = 0.55f
        private const val CORNER = 0.22f
        private const val LETTER = 0.62f
    }
}
