package com.vijayabaskar.nlauncher.widgets

import com.vijayabaskar.nlauncher.settings.PlacedWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetChangesTest {
    private val search = PlacedWidget(appWidgetId = 7, provider = "com.private.app/.SearchWidget", page = 0, x = 0, y = 3, spanX = 4, spanY = 1)
    private val clock = PlacedWidget(appWidgetId = 8, provider = "clock/.Widget", page = 1, x = 0, y = 0, spanX = 2, spanY = 2)

    @Test
    fun `adds, removes and moves are named by id and cells`() {
        val changes = widgetChanges(before = listOf(search, clock), after = listOf(search.copy(y = 2), PlacedWidget(9, "n/.W")))
        assertEquals(
            listOf(
                WidgetChange.Moved(7, from = "p0 (0,3) 4x1", to = "p0 (0,2) 4x1"),
                WidgetChange.Removed(8, from = "p1 (0,0) 2x2"),
                WidgetChange.Added(9, at = "p0 (-1,-1) 1x1"),
            ),
            changes,
        )
        assertEquals(setOf(8), removedIds(listOf(search, clock), listOf(search)))
    }

    @Test
    fun `a write that leaves the widgets alone logs nothing`() {
        assertNull(describeWidgetChanges(widgetChanges(listOf(search), listOf(search)), total = 1))
    }

    @Test
    fun `the log line never carries a provider`() {
        val line = describeWidgetChanges(widgetChanges(listOf(search), emptyList()), total = 0)
        assertEquals("write: removed 7 from p0 (0,3) 4x1; now 0", line)
        assertFalse(listOf(search).describeCells().contains("private"))
    }
}
