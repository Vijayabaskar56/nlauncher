package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import org.junit.Assert.assertEquals
import org.junit.Test

class UndoRulesTest {
    private val widget = PlacedWidget(appWidgetId = 7, provider = "search/.Widget", page = 0, x = 0, y = 3, spanX = 4, spanY = 1)
    private val home = HomeSettings(showClock = true, showMedia = true, tiles = emptyList(), widgets = listOf(widget))

    private fun pending(widget: PlacedWidget) = PendingUndo(label = "Search", tile = null, widget = widget, sequence = 1)

    @Test
    fun `Undo before the removal's write lands restores rather than freeing the widget id`() {
        // Home still shows the widget: the removal was asked for but DataStore has not emitted yet.
        assertEquals(UndoOutcome.Restore, undoOutcome(latest = home, pending = pending(widget)))
    }

    @Test
    fun `Undo after the removal landed restores into the widget's own cells`() {
        val removed = HomeGrid.removing(home, HomeItemKey.Widget(widget.appWidgetId))
        assertEquals(UndoOutcome.Restore, undoOutcome(latest = removed, pending = pending(widget)))
    }

    @Test
    fun `Undo with every page full has no room`() {
        val full = (0 until HomeSettings.MAX_PAGES).flatMap { page ->
            val firstRow = if (page == 0) 2 else 0
            (firstRow until 5).map { row ->
                PlacedWidget(appWidgetId = 100 + page * 10 + row, provider = "other/.Widget", page = page, x = 0, y = row, spanX = 4, spanY = 1)
            }
        }
        val latest = home.copy(widgets = full, pageCount = HomeSettings.MAX_PAGES)
        assertEquals(UndoOutcome.NoRoom, undoOutcome(latest = latest, pending = pending(widget)))
    }
}
