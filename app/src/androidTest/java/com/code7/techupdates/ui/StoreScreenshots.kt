package com.code7.techupdates.ui

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.SingletonImageLoader
import com.code7.techupdates.MainActivity
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.nav_for_you
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import java.io.File

/**
 * The phone and tablet screenshots of the Play listing (tasks 2110, 2233), made by `scripts/store-screenshots.sh`. The whole screen
 * is invented: stories, sites, article and comments come from `docs/play/demo` ([DemoWorld]), the pictures are
 * generated, and a request for anything else fails the test. Only runs with `-e storeScreenshots true`; `-e storeSet
 * wide` runs the tests of the wide layout (sidebar, list and discussion side by side) instead of the narrow ones.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {
    class DemoRule : ExternalResource() {
        lateinit var world: DemoWorld
        lateinit var installed: DemoWorld.Installed

        override fun before() {
            val args = InstrumentationRegistry.getArguments()
            assumeTrue("Only for scripts/store-screenshots.sh", args.getString(ARGUMENT) == "true")
            val tests = InstrumentationRegistry.getInstrumentation().context
            world = DemoWorld(tests, System.currentTimeMillis() / MILLIS_PER_SECOND)
            installed = world.install()
            runBlocking { installed.container.settings.setThemeMode(ThemeMode.LIGHT) }
            SingletonImageLoader.setUnsafe(world.imageLoader())
        }

        override fun after() {
            if (!::installed.isInitialized) return
            SingletonImageLoader.reset()
            installed.database.close()
            assertTrue(
                "Asked for something outside the invented world: ${world.violations}",
                world.violations.isEmpty(),
            )
        }
    }

    @get:Rule(order = 0)
    val demo = DemoRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val wide get() = InstrumentationRegistry.getArguments().getString(SET_ARGUMENT) == "wide"

    @Test
    fun wideNews() {
        assumeTrue(wide)
        awaitRows("news")
        pickFirst("news-item-0")
        capture("01-news-discussion")
    }

    @Test
    fun wideReader() {
        assumeTrue(wide)
        awaitRows("news")
        pickFirst("news-item-0")
        compose.onNode(hasTestTag("discussion-open-article")).performClick()
        await(hasTestTag("reader-hero"))
        await(hasText(ARTICLE_HEADING, substring = true))
        settle()
        capture("02-reader")
    }

    @Test
    fun wideLibrary() {
        assumeTrue(wide)
        awaitRows("news")
        // The last one saved is on top: the story that has comments.
        runBlocking {
            val library = demo.installed.container.libraryRepository
            SAVED.forEach { library.toggleLater(demo.world.byId(it).story, true) }
        }
        compose.onNode(hasTestTag("nav-library")).performClick()
        awaitRows("later")
        pickFirst("later-item-0")
        capture("03-library")
    }

    @Test
    fun wideDark() {
        assumeTrue(wide)
        runBlocking {
            demo.installed.container.settings
                .setThemeMode(ThemeMode.DARK)
        }
        awaitRows("news")
        pickFirst("news-item-0")
        capture("04-dark")
    }

    /** Opens the discussion of the row [tag] in the panel beside the list. */
    private fun pickFirst(tag: String) {
        compose.onNode(hasTestTag(tag)).performClick()
        await(hasText(FIRST_COMMENT, substring = true))
        settle()
    }

    @Test
    fun newsTop() {
        assumeTrue(!wide)
        awaitRows("news")
        capture("01-news-top")
    }

    @Test
    fun reader() {
        assumeTrue(!wide)
        awaitRows("news")
        compose.onNode(hasTestTag("news-item-0")).performClick()
        await(hasTestTag("reader-hero"))
        await(hasText(ARTICLE_HEADING, substring = true))
        settle()
        capture("02-reader")
    }

    @Test
    fun discussion() {
        assumeTrue(!wide)
        awaitRows("news")
        compose.onNode(hasTestTag("news-item-0-comments")).performClick()
        await(hasText(FIRST_COMMENT, substring = true))
        // Replies the app folds by itself are opened, so the three levels show.
        val folded = hasText("hidden", substring = true)
        repeat(MAX_UNFOLDS) {
            if (compose.onAllNodes(folded).fetchSemanticsNodes().isNotEmpty()) {
                compose.onAllNodes(folded)[0].performClick()
                compose.waitForIdle()
            }
        }
        settle()
        capture("03-discussion")
    }

    @Test
    fun search() {
        assumeTrue(!wide)
        awaitRows("news")
        compose.onNode(hasTestTag("news-search")).performClick()
        compose.onNode(hasTestTag("news-search-field")).performTextInput(SEARCH_WORD)
        await(hasTestTag("news-item-4"))
        awaitGone(hasTestTag("news-item-5"))
        compose.onNode(hasTestTag("news-search-field")).performImeAction()
        awaitRows("news")
        settle()
        capture("04-search")
    }

    @Test
    fun forYou() {
        assumeTrue(!wide)
        awaitRows("news")
        // Three opens are enough for the model (Ranking.MIN_SIGNALS); the app's own learner store records them.
        runBlocking {
            SEEDED_OPENS.forEach {
                demo.installed.container.learnerStore.record(
                    SignalKind.OPEN,
                    demo.world.byId(it).story,
                )
            }
        }
        compose.onNode(hasText(string()) and hasClickAction()).performClick()
        awaitRows("foryou")
        settle()
        capture("05-for-you")
    }

    private fun string() = runBlocking { getString(Res.string.nav_for_you) }

    /** Waits until every story row on screen shows its picture (the ones that have one) and the list stopped moving. */
    private fun awaitRows(prefix: String) {
        await(hasTestTag("$prefix-item-0"))
        try {
            compose.waitUntil(TIMEOUT_MILLIS) { missingPictures(prefix) == "" }
        } catch (e: ComposeTimeoutException) {
            capture("failed-$prefix")
            throw AssertionError(
                "Rows without their picture: ${missingPictures(prefix)}; violations ${demo.world.violations}",
                e,
            )
        }
        settle()
    }

    /** What is still missing on the rows now composed: "" when every row that has a picture shows it. */
    private fun missingPictures(prefix: String): String {
        val rows = compose.onAllNodes(rowMatcher(prefix)).fetchSemanticsNodes()
        if (rows.isEmpty()) return "no rows"
        return rows
            .mapNotNull { row ->
                val tag = row.config.getOrNull(SemanticsProperties.TestTag).orEmpty()
                val label =
                    row.config
                        .getOrNull(SemanticsProperties.ContentDescription)
                        .orEmpty()
                        .joinToString(" ")
                val story = demo.world.stories.firstOrNull { label.contains(it.story.title) }
                when {
                    story == null -> "$tag: unknown story '$label'"

                    story.hasPicture &&
                        compose
                            .onAllNodes(
                                hasTestTag("$tag-image"),
                                useUnmergedTree = true,
                            ).fetchSemanticsNodes()
                            .isEmpty() -> "$tag: no picture"

                    else -> null
                }
            }.joinToString("; ")
    }

    private fun rowMatcher(prefix: String) =
        SemanticsMatcher("a $prefix story row") {
            Regex("$prefix-item-\\d+").matches(it.config.getOrNull(SemanticsProperties.TestTag).orEmpty())
        }

    /** Lets the list's fade-in and the pictures' cross-fade end. */
    private fun settle() {
        val end = System.nanoTime() + SETTLE_NANOS
        compose.waitUntil(TIMEOUT_MILLIS) { System.nanoTime() >= end }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val shot = instrumentation.uiAutomation.takeScreenshot()
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), OUTPUT_DIR).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    private fun await(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun awaitGone(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }

    private companion object {
        const val ARGUMENT = "storeScreenshots"
        const val SET_ARGUMENT = "storeSet"
        const val OUTPUT_DIR = "store-screenshots"
        const val TIMEOUT_MILLIS = 30_000L
        const val MAX_UNFOLDS = 6
        const val SETTLE_NANOS = 1_500_000_000L
        const val MILLIS_PER_SECOND = 1000L
        const val PNG_QUALITY = 100
        const val ARTICLE_HEADING = "Sleeping most of the time"
        const val FIRST_COMMENT = "Eleven months on two AA cells"
        const val SEARCH_WORD = "small"
        val SAVED = listOf("9010", "9005", "9002", "9001")
        val SEEDED_OPENS = listOf("9004", "9006", "9009", "9013")
    }
}
