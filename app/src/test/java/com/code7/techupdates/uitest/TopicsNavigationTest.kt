package com.code7.techupdates.uitest

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.MainActivity
import com.code7.techupdates.TechUpdatesApp
import com.code7.techupdates.androidAppContainer
import com.code7.techupdates.data.FakeFeedFetcher
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.remote.Fixtures.json
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.nav_for_you
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.resources.nav_news
import com.code7.techupdates.resources.nav_settings
import com.code7.techupdates.resources.settings_section_appearance
import com.code7.techupdates.resources.topics_add
import com.code7.techupdates.work.PrefetchScheduler
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The way to the Topics screens and back, in the real [MainActivity], with canned HTTP and settings in memory. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicsNavigationTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private lateinit var database: AppDatabase
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun installFakes() {
        // Loading takes real time here (Ktor, Room), with endlessly animating skeletons on screen: Compose
        // would never be idle on an auto-advancing clock, so the await helpers move it instead.
        compose.mainClock.autoAdvance = false
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val hn = MockEngine { json(FRONT_PAGE) }
        app.container =
            androidAppContainer(
                context = app,
                createHnApi = { HnApi(hn) },
                createReaderApi = { ReaderApi(MockEngine { respond("") }) },
                createDatabase = { database },
                createSettingsDataStore = { InMemoryPreferences() },
                createPageSnapshots = { PageSnapshots.None },
                createFeedApi = { FakeFeedFetcher() },
                createPrefetchScheduler = { PrefetchScheduler {} },
            )
    }

    @After
    fun close() {
        scenario?.close()
        database.close()
    }

    private fun launch(intent: Intent = Intent(app, MainActivity::class.java)) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun navItem(label: StringResource) = compose.onNode(hasText(string(label)) and hasClickAction())

    @Test
    fun settings_opensTopics_thenTheEditor_andBackRetracesThem() {
        launch()
        compose.awaitText(FIRST_STORY)
        navItem(Res.string.nav_settings).performClick()
        compose.awaitNode(hasTestTag("settings-topics"))

        compose.onNodeWithTag("settings-topics").performClick()
        compose.awaitNode(hasTestTag("topic-AI"))
        compose.awaitNoText(string(Res.string.nav_library))
        compose.onNodeWithTag("topics-add").performScrollTo().performClick()
        compose.awaitNode(hasTestTag("topic-editor"))
        compose.awaitCondition { compose.onAllNodesWithTag("topics-add").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText(string(Res.string.topics_add)).assertIsDisplayed()

        compose.onNodeWithContentDescription(string(Res.string.icon_back)).performClick()
        compose.awaitCondition { compose.onAllNodesWithTag("topic-editor").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("topic-AI").assertExists()

        compose.onNodeWithContentDescription(string(Res.string.icon_back)).performClick()
        compose.awaitText(string(Res.string.settings_section_appearance))
        compose.awaitCondition { compose.onAllNodesWithTag("topic-AI").fetchSemanticsNodes().isEmpty() }
        navItem(Res.string.nav_settings).assertIsSelected()
    }

    @Test
    fun editChip_inNews_opensTopics_andBackReturns() {
        launch()
        compose.awaitText(FIRST_STORY)
        compose.onNodeWithTag("news-topics-edit").assertDoesNotExist()
        compose
            .onNode(
                hasScrollToKeyAction() and hasAnyDescendant(hasTestTag("news-topic-all")),
            ).performScrollToKey("edit")
        compose.awaitNode(hasTestTag("news-topics-edit"))

        compose.onNodeWithTag("news-topics-edit").performClick()
        compose.awaitNode(hasTestTag("topic-AI"))

        compose.onNodeWithContentDescription(string(Res.string.icon_back)).performClick()
        compose.awaitText(FIRST_STORY)
    }

    @Test
    @Config(qualifiers = UiTestDevice.TABLET_LANDSCAPE)
    fun sidebarEdit_opensTopics() {
        launch()
        compose.awaitText(FIRST_STORY)

        compose.onNodeWithTag("sidebar-topics-edit").performClick()

        compose.awaitNode(hasTestTag("topic-AI"))
    }

    @Test
    @Config(qualifiers = UiTestDevice.TABLET_LANDSCAPE)
    fun wideLayout_opensTopicsOverTheSidebar_andBackReturnsToSettings() {
        launch()
        compose.awaitText(FIRST_STORY)
        compose.onNodeWithTag("nav-settings").performClick()
        compose.awaitNode(hasTestTag("settings-topics"))

        compose.onNodeWithTag("settings-topics").performClick()
        compose.awaitNode(hasTestTag("topic-AI"))
        compose.awaitCondition { compose.onAllNodesWithTag("sidebar").fetchSemanticsNodes().isEmpty() }

        compose.onNodeWithContentDescription(string(Res.string.icon_back)).performClick()
        compose.awaitCondition { compose.onAllNodesWithTag("topic-AI").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("nav-settings").assertIsSelected()
    }

    private fun openTopicsFromChip(prefix: String) {
        compose
            .onNode(
                // The row of chips itself: on For you it is inside the list of stories.
                hasScrollToKeyAction() and hasAnyChild(hasTestTag("$prefix-topic-all")),
            ).performScrollToKey("edit")
        compose.awaitNode(hasTestTag("$prefix-topics-edit"))
        compose.onNodeWithTag("$prefix-topics-edit").performClick()
        compose.awaitNode(hasTestTag("topic-AI"))
    }

    private fun addATopic() {
        compose.onNodeWithTag("topics-add").performScrollTo().performClick()
        compose.awaitNode(hasTestTag("topic-editor"))
        compose.awaitNode(hasTestTag("topic-name"))
        compose.onNodeWithTag("topic-name").performTextInput("Self-hosting")
        compose.onNodeWithTag("topic-keyword-input").performTextInput("self-hosting")
        compose.onNodeWithTag("topic-save").performScrollTo().performClick()
        compose.awaitCondition { compose.onAllNodesWithTag("topic-editor").fetchSemanticsNodes().isEmpty() }
    }

    private fun assertSelected(prefix: String) {
        val chip = hasTestTag("$prefix-topic-${ownId()}")
        compose.awaitNode(chip and isSelected())
        compose.awaitCondition { compose.onAllNodesWithTag("topic-AI").fetchSemanticsNodes().isEmpty() }
    }

    private fun ownId(): String =
        runBlocking {
            app.container.topicSettings.topics
                .first()
                .single { it.builtIn == null }
                .id
        }

    @Test
    fun addingFromNews_showsNewsWithTheNewTopicSelected() {
        launch()
        compose.awaitText(FIRST_STORY)
        openTopicsFromChip("news")

        addATopic()

        assertSelected("news")
        navItem(Res.string.nav_news).assertIsSelected()
    }

    @Test
    fun addingFromForYou_showsForYouWithTheNewTopicSelected() {
        launch()
        compose.awaitText(FIRST_STORY)
        navItem(Res.string.nav_for_you).performClick()
        // The row gets its "Edit" once the topics have been read.
        compose.awaitNode(hasTestTag("foryou-topic-ai"))
        openTopicsFromChip("foryou")

        addATopic()

        assertSelected("foryou")
        navItem(Res.string.nav_for_you).assertIsSelected()
    }

    @Test
    fun addingFromSettings_returnsToTopics() {
        launch()
        compose.awaitText(FIRST_STORY)
        navItem(Res.string.nav_settings).performClick()
        compose.awaitNode(hasTestTag("settings-topics"))
        compose.onNodeWithTag("settings-topics").performClick()
        compose.awaitNode(hasTestTag("topic-AI"))

        addATopic()

        compose.awaitNode(hasTestTag("topic-${ownId()}"))
        compose.onNodeWithTag("topic-AI").assertExists()
    }

    @Test
    fun typedText_outlivesARotation() {
        launch()
        compose.awaitText(FIRST_STORY)
        openTopicsFromChip("news")
        compose.onNodeWithTag("topics-add").performScrollTo().performClick()
        compose.awaitNode(hasTestTag("topic-name"))
        compose.onNodeWithTag("topic-name").performTextInput("Linux")
        compose.onNodeWithTag("topic-keyword-input").performTextInput("kernel,")
        compose.awaitNode(hasTestTag("topic-keyword-kernel"))
        compose.onNodeWithTag("topic-keyword-input").performTextInput("ubuntu")
        compose.awaitNode(hasTestTag("topic-keyword-input") and hasText("ubuntu", substring = true))

        scenario!!.recreate()
        compose.awaitNode(hasTestTag("topic-name"))

        compose.awaitNode(hasTestTag("topic-name") and hasText("Linux"))
        compose.awaitNode(hasTestTag("topic-keyword-kernel"))
        compose.onNodeWithTag("topic-keyword-input").assertTextContains("ubuntu", substring = true)
    }

    /** In-memory settings: the app's DataStore is a process-wide singleton that would leak between tests. */
    private class InMemoryPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private companion object {
        const val FIRST_STORY = "AI made self-hosting fun again"
        const val FRONT_PAGE = "search_front_page.json"
    }
}
