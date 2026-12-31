package com.code7.techupdates.ui.topics

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.TopicSettings
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.topics_delete_title
import com.code7.techupdates.resources.topics_limit
import com.code7.techupdates.resources.topics_move_down
import com.code7.techupdates.resources.topics_move_up
import com.code7.techupdates.resources.topics_reset_title
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.RecordingTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val Defaults = FeedTopic.Defaults.map { it.id }
private const val OWN = "own-00000000"

/** Every move that reaches the store. */
private class CountingTopics(
    private val real: TopicSettings,
) : TopicSettings by real {
    val moves = mutableListOf<Pair<String, Int>>()

    override suspend fun move(
        id: String,
        toIndex: Int,
    ) {
        moves += id to toIndex
        real.move(id, toIndex)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicsScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val topics = CountingTopics(inMemoryTopics())
    private val feedback = RecordingTouchFeedback()
    private var backs = 0
    private var adds = 0
    private val edited = mutableListOf<String>()

    private fun launch(direction: LayoutDirection = LayoutDirection.Ltr) {
        val viewModel = TopicsViewModel(topics)
        compose.setContent {
            CompositionLocalProvider(
                LocalTouchFeedback provides feedback,
                LocalLayoutDirection provides direction,
            ) {
                Code7Theme(dynamicColor = false) {
                    TopicsRoute({ backs++ }, { adds++ }, { edited += it }, viewModel)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun addOwn(vararg names: String) = runBlocking { names.forEach { topics.add(it, listOf(it.lowercase())) } }

    private fun stored() = runBlocking { topics.topics.first() }

    private fun ids() = stored().map { it.id }

    private fun row(id: String) = compose.onNodeWithTag("topic-$id")

    private fun tagged(tag: String) = compose.onNodeWithTag(tag)

    private fun openMenu(id: String) {
        tagged("topic-menu-$id").performScrollTo().performClick()
    }

    private fun rowBounds(id: String) = row(id).fetchSemanticsNode().boundsInRoot

    private fun cardTop() = tagged("topics-card").fetchSemanticsNode().boundsInRoot.top

    /** The middle of the handle of [id], in the card's coordinates. */
    private fun handle(id: String): Offset {
        val handle = compose.onNodeWithTag("topic-handle-$id", useUnmergedTree = true).fetchSemanticsNode()
        val card = tagged("topics-card").fetchSemanticsNode().boundsInRoot
        return handle.boundsInRoot.center - card.topLeft
    }

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        tagged("topics-card").performTouchInput(block)
        compose.waitForIdle()
    }

    private fun rowHeight() = rowBounds("ML").top - rowBounds("AI").top

    private fun actions(id: String) = row(id).fetchSemanticsNode().config[SemanticsActions.CustomActions]

    private fun customAction(
        id: String,
        label: String,
    ) {
        compose.runOnUiThread { actions(id).first { it.label == label }.action() }
        compose.waitForIdle()
    }

    @Test
    fun listsEveryTopicInOrder_withKeywordsForOwnOnes_andWithoutAll() {
        addOwn("Linux")
        launch()
        val tops = (Defaults + OWN).map { rowBounds(it).top }
        assertEquals(tops.sorted(), tops)
        tagged("topic-ALL").assertDoesNotExist()
        compose.onNodeWithText("linux", useUnmergedTree = true).assertExists()
    }

    @Test
    fun theSwitchHidesAndShows_withASound() {
        launch()
        row("ML").assertIsOn().performClick()
        row("ML").assertIsOff()
        assertEquals(false, stored()[1].visible)
        row("ML").performClick()
        row("ML").assertIsOn()
        assertEquals(listOf(FeedbackEvent.SELECT, FeedbackEvent.SELECT), feedback.events)
    }

    @Test
    fun menuOfABuiltInTopic_onlyMoves_andTheFirstCannotMoveUp() {
        launch()
        openMenu("AI")
        tagged("topic-up").assertIsNotEnabled()
        tagged("topic-down").assertIsEnabled()
        tagged("topic-edit").assertDoesNotExist()
        tagged("topic-delete").assertDoesNotExist()
    }

    @Test
    fun menuOfTheLastOwnTopic_cannotMoveDown_andEditOpensIt() {
        addOwn("Linux")
        launch()
        openMenu(OWN)
        tagged("topic-down").assertIsNotEnabled()
        tagged("topic-up").assertIsEnabled()
        tagged("topic-delete").assertExists()
        tagged("topic-edit").performClick()
        assertEquals(listOf(OWN), edited)
        tagged("topic-edit").assertDoesNotExist()
    }

    @Test
    fun moveDownAndUpInTheMenu_reorderWithASound() {
        launch()
        openMenu("AI")
        tagged("topic-down").performClick()
        compose.waitForIdle()
        assertEquals(listOf("ML", "AI"), ids().take(2))
        openMenu("AI")
        tagged("topic-up").performClick()
        compose.waitForIdle()
        assertEquals(Defaults, ids())
        assertEquals(listOf(FeedbackEvent.SELECT, FeedbackEvent.SELECT), feedback.events)
    }

    @Test
    fun screenReadersMoveByCustomActions_whichStopAtBothEnds() {
        launch()
        val up = string(Res.string.topics_move_up)
        val down = string(Res.string.topics_move_down)
        assertEquals(listOf(down), actions("AI").map { it.label })
        assertEquals(listOf(up), actions("Startups").map { it.label })
        assertEquals(listOf(up, down), actions("ML").map { it.label })

        customAction("ML", up)
        assertEquals(listOf("ML", "AI"), ids().take(2))
        customAction("ML", down)
        assertEquals(Defaults, ids())
        assertEquals(listOf(FeedbackEvent.SELECT, FeedbackEvent.SELECT), feedback.events)
    }

    @Test
    fun deleteAsksFirst() {
        addOwn("Linux")
        launch()
        openMenu(OWN)
        tagged("topic-delete").performClick()
        compose.onNodeWithText(string(Res.string.topics_delete_title, "Linux")).assertExists()
        tagged("topics-cancel").performClick()
        row(OWN).assertExists()

        openMenu(OWN)
        tagged("topic-delete").performClick()
        assertEquals(Defaults + OWN, ids())
        tagged("topics-confirm").performClick()
        compose.waitForIdle()
        row(OWN).assertDoesNotExist()
        assertEquals(Defaults, ids())
    }

    @Test
    fun resetAsksFirst_andKeepsOwnTopics() {
        addOwn("Linux")
        runBlocking {
            topics.setVisible("AI", false)
            topics.move(OWN, 0)
        }
        launch()
        tagged("topics-reset").performClick()
        compose.onNodeWithText(string(Res.string.topics_reset_title)).assertExists()
        tagged("topics-cancel").performClick()
        row("AI").assertIsOff()

        tagged("topics-reset").performClick()
        assertTrue(feedback.events.isEmpty())
        tagged("topics-confirm").performClick()
        compose.waitForIdle()
        assertEquals(Defaults + OWN, ids())
        row("AI").assertIsOn()
        assertEquals(listOf(FeedbackEvent.SELECT), feedback.events)
    }

    @Test
    fun addAndBackCallOut() {
        launch()
        tagged("topics-add").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithContentDescription(string(Res.string.icon_back)).performClick()
        assertEquals(1, adds)
        assertEquals(1, backs)
    }

    @Test
    fun atTwelveOwnTopics_addIsOff_andALineSaysWhy() {
        addOwn(*Array(11) { "Own $it" })
        launch()
        tagged("topics-add").performScrollTo().assertIsEnabled()
        tagged("topics-limit").assertDoesNotExist()

        addOwn("Last")
        compose.waitForIdle()
        tagged("topics-add").performScrollTo().assertIsNotEnabled().performClick()
        compose.onNodeWithText(string(Res.string.topics_limit, 12)).assertExists()
        assertEquals(0, adds)
    }

    @Test
    fun draggingAcrossRows_ticksForEach_andWritesOnceOnDrop() {
        launch()
        val start = handle("AI")
        val step = rowHeight()
        touch { down(start) }
        repeat(3) { index -> touch { moveTo(start + Offset(0f, step * (index + 1))) } }
        assertEquals(List(3) { FeedbackEvent.TICK }, feedback.events)
        assertTrue(topics.moves.isEmpty())
        // The rows it passed have made room.
        assertTrue(rowBounds("ML").top - cardTop() < step / 2)

        touch { up() }
        assertEquals(listOf("AI" to 3), topics.moves)
        assertEquals(listOf("ML", "Security", "Programming", "AI"), ids().take(4))
        assertTrue(rowBounds("Programming").top < rowBounds("AI").top)
        // Dragging is not a tap on the row.
        row("AI").assertIsOn()
    }

    @Test
    fun draggingUp_movesTheRowBeforeTheOnesItPassed() {
        launch()
        val start = handle("Space")
        val step = rowHeight()
        touch {
            down(start)
            moveTo(start - Offset(0f, step * 2))
            up()
        }
        assertEquals(listOf("Space" to 3), topics.moves)
        assertEquals(List(2) { FeedbackEvent.TICK }, feedback.events)
    }

    @Test
    fun rightToLeft_theHandleIsAtTheRight_andDrags() {
        launch(LayoutDirection.Rtl)
        val start = handle("AI")
        val card = tagged("topics-card").fetchSemanticsNode().boundsInRoot
        assertTrue(start.x > card.width / 2)
        val step = rowHeight()
        touch {
            down(start)
            moveTo(start + Offset(0f, step))
            up()
        }
        assertEquals(listOf("AI" to 1), topics.moves)
    }

    @Test
    fun aStoreUpdateDuringADrag_leavesTheRowUnderTheFinger() {
        launch()
        val start = handle("AI")
        val step = rowHeight()
        touch {
            down(start)
            moveTo(start + Offset(0f, step * 2))
        }
        val held = rowBounds("AI").top
        feedback.events.clear()

        runBlocking {
            topics.setVisible("Security", false)
            topics.add("Zig", listOf("zig"))
        }
        compose.waitForIdle()
        runBlocking { topics.move("Space", 0) }
        topics.moves.clear()
        compose.waitForIdle()
        assertEquals(held, rowBounds("AI").top, 2f)
        // What the store did is not a row the finger passed.
        assertTrue(feedback.events.isEmpty())

        touch { moveTo(start + Offset(0f, step * 3)) }
        touch { up() }
        assertEquals(listOf("AI" to 3), topics.moves)
        assertEquals(listOf("Space", "ML", "Security", "AI"), ids().take(4))
        assertEquals(listOf(FeedbackEvent.TICK), feedback.events)
    }

    @Test
    fun deletingTheDraggedTopicMeanwhile_endsTheDragWithoutAWrite() {
        addOwn("Linux")
        runBlocking { topics.move(OWN, 0) }
        topics.moves.clear()
        launch()
        val start = handle(OWN)
        touch {
            down(start)
            moveTo(start + Offset(0f, rowHeight()))
        }
        runBlocking { topics.delete(OWN) }
        compose.waitForIdle()
        touch { up() }
        assertTrue(topics.moves.isEmpty())
        assertEquals(Defaults, ids())
    }

    @Test
    fun aTapOrACancelledDragOnAHandle_changesNothing() {
        launch()
        val start = handle("ML")
        val step = rowHeight()
        touch {
            down(start)
            up()
        }
        row("ML").assertIsOn()
        touch {
            down(start)
            moveTo(start + Offset(0f, step * 2))
            cancel()
        }
        assertTrue(topics.moves.isEmpty())
        assertTrue(rowBounds("ML").top < rowBounds("Security").top)
    }

    @Test
    @Config(qualifiers = "w474dp-h524dp-xhdpi")
    fun holdingARowAtTheBottom_scrollsOn_andDropsItThere() {
        addOwn(*Array(6) { "Own $it" })
        launch()
        val start = handle("AI")
        val screen = compose.onNodeWithTag("topics-list").fetchSemanticsNode().boundsInRoot
        val bottom = screen.bottom - cardTop() - 4f
        touch {
            down(start)
            moveTo(Offset(start.x, bottom))
        }
        compose.waitForIdle()
        touch { up() }
        assertEquals("AI", ids().last())
        assertEquals(1, topics.moves.size)
    }
}
