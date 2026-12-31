package com.code7.techupdates.ui.topics

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/** A dropped row: [id] goes to [toIndex] of the list, which makes it [order]. */
internal data class Drop(
    val id: String,
    val toIndex: Int,
    val order: List<String>,
)

/**
 * Dragging a row of a column of rows, which may differ in height. The rows stay where they are composed and are only
 * drawn elsewhere ([offsetOf]) until the drop, so the drag survives recomposition and changes to the list. Positions
 * are in pixels from the top of the list; [listTop] is where that is in the scrolling content. [onPass] is called for
 * each row the dragged one passes.
 */
@Stable
@Suppress("TooManyFunctions") // one per step of a drag
internal class ReorderState(
    private val scroll: ScrollState,
    private val onPass: () -> Unit,
) {
    private val ids = mutableStateListOf<String>()
    private val heights = mutableStateMapOf<String, Int>()

    var draggedId by mutableStateOf<String?>(null)
        private set
    var listTop by mutableIntStateOf(0)

    /** Where the finger is, from the top of the visible part of the content. */
    private var fingerY by mutableFloatStateOf(0f)

    /** How far below the top of the dragged row the finger took it. */
    private var grab = 0f

    /** Where the finger was when it took the row: only moving on towards an end scrolls there. */
    private var startY = 0f
    private var passed = 0

    /** The list as it is now. A dragged row that is gone ends the drag. */
    fun setRows(rows: List<String>) {
        if (rows == ids.toList()) return
        ids.clear()
        ids.addAll(rows)
        if (draggedId !in ids) draggedId = null
        passed = target()
    }

    fun setHeight(
        id: String,
        height: Int,
    ) {
        heights[id] = height
    }

    private fun height(id: String) = heights[id] ?: 0

    private fun slotTop(index: Int) = ids.take(index).sumOf(::height)

    /** Takes the row at [y]. */
    fun start(y: Float) {
        var top = 0
        val id = ids.firstOrNull { id -> (y < top + height(id)).also { if (!it) top += height(id) } } ?: return
        grab = y - top
        fingerY = listTop + y - scroll.value
        startY = fingerY
        draggedId = id
        passed = ids.indexOf(id)
    }

    /** The finger is at [y] of the list. */
    fun drag(y: Float) {
        fingerY = listTop + y - scroll.value
        pass()
    }

    /** Counts the rows passed since the last call, after the finger or the content moved. */
    fun pass() {
        if (draggedId == null) return
        val now = target()
        repeat(abs(now - passed)) { onPass() }
        passed = now
    }

    private fun draggedTop(id: String): Float {
        val free = slotTop(ids.size) - height(id)
        return (fingerY + scroll.value - listTop - grab).coerceIn(0f, free.coerceAtLeast(0).toFloat())
    }

    /** The index the dragged row would be dropped at. */
    private fun target(): Int {
        val dragged = draggedId ?: return 0
        val top = draggedTop(dragged)
        var otherTop = 0
        return ids.filter { it != dragged }.count { id ->
            (top > otherTop + height(id) / 2f).also { otherTop += height(id) }
        }
    }

    /** How far from its place the row [id] is drawn. */
    fun offsetOf(id: String): Float {
        val dragged = draggedId
        val from = ids.indexOf(dragged)
        val index = ids.indexOf(id)
        return when {
            dragged == null || from < 0 || index < 0 -> 0f
            id == dragged -> draggedTop(id) - slotTop(from)
            else -> madeRoom(index, from, target(), height(dragged).toFloat())
        }
    }

    /** How far the row at [index] moves while the one from [from] is over [to]. */
    private fun madeRoom(
        index: Int,
        from: Int,
        to: Int,
        height: Float,
    ): Float =
        when (index) {
            in (from + 1)..to -> -height
            in to..<from -> height
            else -> 0f
        }

    /**
     * How fast to scroll, in pixels per second: up (negative) or down when the finger is within [edge] of an end of the
     * visible part.
     */
    fun scrollSpeed(
        edge: Float,
        fastest: Float,
    ): Float {
        if (draggedId == null || edge <= 0f) return 0f
        val above = edge - fingerY
        val below = fingerY - (scroll.viewportSize - edge)
        return when {
            above > 0f && fingerY < startY -> -fastest * (above / edge).coerceAtMost(1f)
            below > 0f && fingerY > startY -> fastest * (below / edge).coerceAtMost(1f)
            else -> 0f
        }
    }

    /** Ends the drag; null when the row stays where it was. */
    fun drop(): Drop? {
        val dropped =
            draggedId?.let { id ->
                val to = target()
                val order = ids.filter { it != id }.toMutableList().apply { add(to, id) }
                Drop(id, to, order).takeIf { to != ids.indexOf(id) }
            }
        draggedId = null
        return dropped
    }

    fun cancel() {
        draggedId = null
    }
}
