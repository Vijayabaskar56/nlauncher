package com.vijayabaskar.nlauncher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The slot math of a folder's tile, plain Kotlin with no Android dependencies. */
class FolderSlotsTest {
    private fun members(count: Int) = (0 until count).map { FolderPreviewSlot.App(it) }
    private val empty = FolderPreviewSlot.Empty

    @Test
    fun aSmallFolderShowsA2x2Preview() {
        assertEquals(listOf(empty, empty, empty, empty), folderPreviewSlots(0, large = false))
        assertEquals(members(4), folderPreviewSlots(4, large = false))
        assertEquals(members(4), folderPreviewSlots(5, large = false))
        assertEquals(members(4), folderPreviewSlots(20, large = false))
        assertEquals(listOf(0, 1, 4, 4, 4), listOf(0, 1, 4, 5, 20).map { folderPreviewCount(it, large = false) })
    }

    @Test
    fun aLargeFolderShowsItsAppsInA3x3Grid() {
        assertEquals(List(9) { empty }, folderPreviewSlots(0, large = true))
        assertEquals(members(1) + List(8) { empty }, folderPreviewSlots(1, large = true))
        assertEquals(members(4) + List(5) { empty }, folderPreviewSlots(4, large = true))
        assertEquals(members(8) + empty, folderPreviewSlots(8, large = true))
    }

    @Test
    fun aLargeFolderWithExactlyNineAppsShowsAllOfThemWithoutAMoreMark() {
        val slots = folderPreviewSlots(9, large = true)
        assertEquals(members(9), slots)
        assertFalse(FolderPreviewSlot.More in slots)
        assertEquals(9, folderPreviewCount(9, large = true))
    }

    @Test
    fun aLargeFolderWithMoreThanNineAppsKeepsItsLastSlotForTheMoreMark() {
        val slots = folderPreviewSlots(10, large = true)
        assertEquals(members(8) + FolderPreviewSlot.More, slots)
        assertTrue(FolderPreviewSlot.More in slots)
        assertEquals(members(8) + FolderPreviewSlot.More, folderPreviewSlots(14, large = true))
        assertEquals(members(8) + FolderPreviewSlot.More, folderPreviewSlots(20, large = true))
        assertEquals(listOf(0, 4, 9, 8, 8), listOf(0, 4, 9, 10, 20).map { folderPreviewCount(it, large = true) })
    }

    @Test
    fun aSmallFolderNeverHasAMoreMark() {
        assertEquals(members(4), folderPreviewSlots(10, large = false))
        assertFalse(FolderPreviewSlot.More in folderPreviewSlots(10, large = false))
    }
}
