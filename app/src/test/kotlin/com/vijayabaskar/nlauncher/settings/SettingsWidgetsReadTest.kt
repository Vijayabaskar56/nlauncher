package com.vijayabaskar.nlauncher.settings

import java.io.ByteArrayInputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsWidgetsReadTest {
    private val widgets = listOf(
        PlacedWidget(appWidgetId = 7, provider = "search/.Widget", page = 0, x = 0, y = 3, spanX = 4, spanY = 1),
        PlacedWidget(appWidgetId = 8, provider = "clock/.Widget", page = 1, x = 2, y = 0, spanX = 2, spanY = 2),
        // Legacy and unplaced entries are laid out on read, never dropped.
        PlacedWidget(appWidgetId = 9, provider = "notes/.Widget"),
    )
    private val settings = LauncherSettings(home = HomeSettings(showClock = false, pageCount = 2, tiles = emptyList(), widgets = widgets))

    @Test
    fun `a written document reads back with every widget`() {
        val read = SettingsJson.decode(SettingsJson.encode(settings))
        assertEquals(widgets.map { widget -> widget.appWidgetId }, read.home.widgets.map { widget -> widget.appWidgetId })
    }

    @Test
    fun `an entry this build cannot read is the only one lost, and the read reports it`() = runTest {
        val text = """{"home":{"showClock":false,"pageCount":2,"tiles":[],"widgets":[
            {"appWidgetId":7,"provider":"search/.Widget","page":0,"x":0,"y":3,"spanX":4,"spanY":1},
            {"appWidgetId":"broken","provider":"clock/.Widget"}
        ]}}"""
        assertEquals(2, SettingsJson.storedWidgetEntries(text))
        val reports = mutableListOf<Pair<Int, Int>>()
        val read = WidgetCountingSerializer { stored, kept -> reports += stored to kept }
            .readFrom(ByteArrayInputStream(text.encodeToByteArray()))
        assertEquals(listOf(7), read.home.widgets.map { widget -> widget.appWidgetId })
        assertEquals(listOf(2 to 1), reports)
    }

    @Test
    fun `text with no widget list has nothing to count`() {
        assertNull(SettingsJson.storedWidgetEntries("{}"))
        assertNull(SettingsJson.storedWidgetEntries("not json"))
    }
}
