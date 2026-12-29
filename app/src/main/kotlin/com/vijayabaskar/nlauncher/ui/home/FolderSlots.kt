package com.vijayabaskar.nlauncher.ui.home

// Plain Kotlin with no Android imports, so the folder tile's slot rules are unit tested on the JVM.

/** What one slot of a folder's tile shows. */
internal sealed interface FolderPreviewSlot {
    /** The member at [index] of the folder's visible apps, in the folder's order. */
    data class App(val index: Int) : FolderPreviewSlot

    /** The last slot of a large folder that has more apps inside than the tile can show. */
    data object More : FolderPreviewSlot

    data object Empty : FolderPreviewSlot
}

private const val SMALL_FOLDER_COLUMNS = 2
private const val LARGE_FOLDER_COLUMNS = 3
private const val SMALL_FOLDER_SLOTS = SMALL_FOLDER_COLUMNS * SMALL_FOLDER_COLUMNS
private const val LARGE_FOLDER_SLOTS = LARGE_FOLDER_COLUMNS * LARGE_FOLDER_COLUMNS

/**
 * How many of [count] apps a folder's tile shows: four when it is small in its 2x2 grid. A [large]
 * one shows nine in its 3x3 grid, or eight with its last slot kept for the mark that says there are
 * more. Exactly nine apps fill all nine slots, with no mark.
 */
internal fun folderPreviewCount(count: Int, large: Boolean): Int = when {
    !large -> count.coerceAtMost(SMALL_FOLDER_SLOTS)
    count > LARGE_FOLDER_SLOTS -> LARGE_FOLDER_SLOTS - 1
    else -> count
}

/** Every slot of a folder tile for [count] apps, in layout order: which app, the more mark, or empty. */
internal fun folderPreviewSlots(count: Int, large: Boolean): List<FolderPreviewSlot> {
    val columns = if (large) LARGE_FOLDER_COLUMNS else SMALL_FOLDER_COLUMNS
    val slotTotal = columns * columns
    val shown = folderPreviewCount(count, large)
    val hasMore = large && count > shown
    return List(slotTotal) { slot ->
        when {
            slot < shown -> FolderPreviewSlot.App(slot)
            hasMore && slot == slotTotal - 1 -> FolderPreviewSlot.More
            else -> FolderPreviewSlot.Empty
        }
    }
}
