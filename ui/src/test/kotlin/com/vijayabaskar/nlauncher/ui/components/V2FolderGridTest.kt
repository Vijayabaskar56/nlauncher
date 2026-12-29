package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.V2Spacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V2FolderGridTest {
    @Test
    fun `a typical large folder extends each slot's touch area to 48dp`() {
        val grid = v2FolderGrid(V2FolderSize.TwoByTwo, 176.dp)
        assertTrue(grid.canUseSlotTargets)
        assertTrue("the visual cell stays compact: ${grid.cell}", grid.cell < V2Spacing.touchTarget)
        assertEquals(V2Spacing.touchTarget, grid.slotTouch)
        assertTrue("touch areas never overlap: ${grid.pitch}", grid.pitch >= grid.slotTouch)
    }

    @Test
    fun `a dense large folder cannot reach 48dp per slot so direct slots turn off`() {
        val grid = v2FolderGrid(V2FolderSize.TwoByTwo, 113.dp)
        assertFalse(grid.canUseSlotTargets)
        assertEquals(grid.cell, grid.slotTouch)
        assertTrue("the pitch is too tight: ${grid.pitch}", grid.pitch < V2Spacing.touchTarget)
    }

    @Test
    fun `a large enough folder keeps its visual cell as the touch target`() {
        val grid = v2FolderGrid(V2FolderSize.TwoByTwo, 220.dp)
        assertTrue(grid.canUseSlotTargets)
        assertEquals(grid.cell, grid.slotTouch)
        assertTrue(grid.cell >= V2Spacing.touchTarget)
    }
}
