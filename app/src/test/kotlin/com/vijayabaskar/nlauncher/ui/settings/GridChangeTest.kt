package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class GridChangeTest {
    private val home = HomeSettings(tiles = emptyList(), layout = HomeLayout(columns = 4, rows = 5))

    @Test
    fun twoQuickChangesBothLand() {
        // Both taps come from the same frame, so neither saw the other's write. Each change must
        // keep the dimension it did not pick from the stored settings, not from that frame.
        val afterColumns = applyGridChange(home, GridChange.Columns(5))!!
        val afterRows = applyGridChange(afterColumns, GridChange.Rows(6))!!

        assertEquals(5, afterRows.layout.columns)
        assertEquals(6, afterRows.layout.rows)
    }

    @Test
    fun pickingTheStoredValueChangesNothing() {
        assertSame(home, applyGridChange(home, GridChange.Columns(4)))
    }

    @Test
    fun aGridWithNoRoomIsRefused() {
        val crowded = HomeSettings(
            tiles = emptyList(),
            layout = HomeLayout(columns = HomeLayout.MAX_COLUMNS, rows = HomeLayout.MAX_ROWS),
        ).let { start ->
            (0 until HomeLayout.MAX_COLUMNS * HomeLayout.MAX_ROWS * HomeSettings.MAX_PAGES).fold(start) { current, index ->
                when (val placed = HomeGrid.addingApp(current, "app$index", preferredPage = 0)) {
                    is HomeResult.Placed -> placed.home
                    else -> current
                }
            }
        }

        assertNull(applyGridChange(crowded, GridChange.Columns(HomeLayout.MIN_COLUMNS)))
    }
}
