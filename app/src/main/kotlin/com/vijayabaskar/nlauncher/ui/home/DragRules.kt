package com.vijayabaskar.nlauncher.ui.home

/*
 * The decisions behind dragging tiles and widgets on Home, as plain Kotlin with no Android or
 * Compose imports, so they run in JVM tests. F0 holds the signatures and stubs; WP-B fills them
 * in and adds DragRulesTest.
 */

/** The actions the drag bar offers while an app tile is dragged. */
internal enum class DragBarAction { Remove, AppInfo, Uninstall }

/** Where a drag at a point lands. A bar action beats the dock, which beats a page cell. */
internal sealed interface DropTarget {
    data object None : DropTarget
    data class Bar(val action: DragBarAction) : DropTarget
    data class Dock(val slot: Int) : DropTarget
    data class Cell(val page: Int, val x: Int, val y: Int) : DropTarget
}

/** One grid cell on a page. */
internal data class GridCell(val x: Int, val y: Int)

/**
 * The cell at ([x], [y]) in page coordinates: [columns] x [rows] cells of [cellWidth] x
 * [cellHeight] with [gap] between them, starting at ([left], [top]). Uses floor division, edges
 * inclusive, and null outside the grid. F0 stub; WP-B implements.
 */
internal fun cellAt(
    x: Float,
    y: Float,
    left: Float,
    top: Float,
    cellWidth: Float,
    cellHeight: Float,
    gap: Float,
    columns: Int,
    rows: Int,
): GridCell? = null

/** One hit area of the drag bar, in the same pixel coordinates as the drag position. */
internal data class BarHit(
    val action: DragBarAction,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** Where the drag bar, dock and current page are, in pixels. */
internal data class DropLayout(
    val barHits: List<BarHit> = emptyList(),
    val dockLeft: Float = 0f,
    val dockTop: Float = 0f,
    val dockCellPitch: Float = 0f,
    val dockSlots: Int = 0,
    val page: Int = 0,
    val pageLeft: Float = 0f,
    val pageTop: Float = 0f,
    val cellWidth: Float = 0f,
    val cellHeight: Float = 0f,
    val gap: Float = 0f,
    val columns: Int = 0,
    val rows: Int = 0,
    val headerRows: Int = 0,
)

internal object DropRules {
    /**
     * Where a drag at ([x], [y]) lands: a bar action wins over the dock, the dock over a page
     * cell, and outside all of them is [DropTarget.None]. F0 stub; WP-B implements.
     */
    fun targetAt(x: Float, y: Float, layout: DropLayout): DropTarget = DropTarget.None
}

/** A page flip asked for by dwelling in an edge band. */
internal enum class EdgeFlip { Previous, Next }

/**
 * Decides when holding a drag in a side band flips the page: [bandWidth] wide at each edge,
 * after [dwellMs] of dwelling, re-armed once the drag leaves the band by [rearmDistance] or the
 * flip ends. F0 stub; WP-B implements.
 */
internal class EdgeFlipRules(
    private val bandWidth: Float,
    private val dwellMs: Long = 500L,
    private val rearmDistance: Float = 8f,
) {
    /**
     * Feeds the drag position [x] on [page] of [pageCount] committed pages. [hasPendingPage] is
     * true while the empty page past the last one is already showing. Returns the flip to run,
     * or null.
     */
    fun onDrag(x: Float, page: Int, pageCount: Int, hasPendingPage: Boolean, nowMs: Long): EdgeFlip? = null

    /** The drag left the screen or lifted. */
    fun onEnd() = Unit

    /** The flip finished or was cancelled; the bands can arm again. */
    fun onFlipEnded() = Unit
}

internal object ResizeRules {
    /**
     * The span a resize becomes after dragging [deltaCells] cells in one axis: rounded at half a
     * cell, then clamped to [minSpan]..[maxSpan] and the grid's [gridSpan]. F0 stub; WP-B
     * implements.
     */
    fun spanFor(
        startSpan: Int,
        deltaCells: Float,
        minSpan: Int = 1,
        maxSpan: Int = Int.MAX_VALUE,
        gridSpan: Int = maxSpan,
    ): Int = startSpan
}

/**
 * Guards one drag: the first pointer owns it, a second finger is ignored, cancel restores the
 * pre-drag state, and a drop commits at most one mutation. F0 stub; WP-B implements.
 */
internal class DragLifecycle<T>(initial: T) {
    var value: T = initial
        private set

    var isDragging: Boolean = false
        private set

    /** A finger went down; true only for the first pointer while idle. */
    fun onDown(pointerId: Any): Boolean = false

    /** Tracks the dragged value without committing it. */
    fun onMove(pointerId: Any, next: T) = Unit

    /** The finger lifted; runs [commit] once for the owning pointer. */
    fun onDrop(pointerId: Any, commit: (T) -> Unit): Boolean = false

    /** The drag was cancelled; restores the value from before [onDown]. */
    fun onCancel(pointerId: Any): Boolean = false
}
