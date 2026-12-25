package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.backup.BackupFile
import com.vijayabaskar.nlauncher.backup.BackupRead
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.LauncherSettingsSerializer
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.SettingsJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The clock as a widget: how an older build's header row becomes one, and the row the media card keeps. */
class ClockWidgetGridTest {
    private fun read(home: String): HomeSettings = SettingsJson.decode("""{"home":$home}""").home

    private fun reread(home: HomeSettings): HomeSettings =
        SettingsJson.decode(SettingsJson.encode(LauncherSettings(home = home))).home

    private fun HomeSettings.clocks() = widgets.filter { widget -> widget.builtinKind == BuiltinWidgetKind.Clock }

    private fun HomeSettings.clock() = clocks().single()

    private fun PlacedWidget.rect() = CellRect(x, y, spanX, spanY)

    private val items = """"layout":{"columns":5,"rows":6},
        "tiles":[{"kind":"App","page":0,"x":0,"y":2,"appId":"a"},{"kind":"App","page":-1,"x":1,"y":0,"appId":"d"}],
        "widgets":[{"appWidgetId":-1,"provider":"nlauncher:builtin:music","page":0,"x":1,"y":2,"spanX":4,"spanY":2},
                   {"appWidgetId":7,"provider":"search/.Widget","page":1,"x":0,"y":0,"spanX":4,"spanY":1}]"""

    private val upgraded = read("""{"showClock":true,"showMedia":true,$items}""")

    @Test
    fun `the header clock becomes a widget in its own row and nothing else moves`() {
        val clock = upgraded.clock()
        assertEquals(0, clock.page)
        assertEquals(CellRect(0, 0, spanX = 5, spanY = 1), clock.rect())
        assertEquals("the media card stays under it", 1, HomeGrid.reservedRow(upgraded))

        val without = read("""{"showClock":false,"showMedia":false,$items}""")
        assertEquals(without.tiles, upgraded.tiles)
        assertEquals(without.widgets, upgraded.widgets - clock)
        assertEquals("its id is nobody else's", 3, upgraded.widgets.map { widget -> widget.appWidgetId }.toSet().size)
    }

    @Test
    fun `a file with no clock setting had the clock on`() {
        assertEquals(1, read("{$items}").clocks().size)
        assertEquals(1, SettingsJson.decode("{}").home.clocks().size)
        assertEquals("an unreadable value too", 1, read("""{"showClock":"yes please",$items}""").clocks().size)
    }

    @Test
    fun `a clock that was off stays off and the media card keeps the first row`() {
        val home = read("""{"showClock":false,"showMedia":true,"tiles":[{"kind":"App","page":0,"x":0,"y":1,"appId":"a"}]}""")
        assertEquals(emptyList<PlacedWidget>(), home.widgets)
        assertEquals(0, HomeGrid.reservedRow(home))
        assertEquals(1, home.tiles!!.single().y)
    }

    @Test
    fun `it runs once, so a moved clock stays and a removed one never comes back`() {
        assertEquals(upgraded, reread(upgraded))

        val key = HomeItemKey.Widget(upgraded.clock().appWidgetId)
        val moved = HomeGrid.moving(upgraded, key, page = 1, x = 0, y = 3)
        assertEquals(CellRect(0, 3, spanX = 5, spanY = 1), reread(moved).clock().rect())

        val removed = HomeGrid.removing(upgraded, key)
        assertEquals(emptyList<PlacedWidget>(), reread(reread(removed)).clocks())
        assertEquals("the card does not move into the gap", 1, HomeGrid.reservedRow(reread(removed)))
    }

    @Test
    fun `an old backup gives one clock however often it is restored, and one of this build gives what it held`() {
        fun restore(home: String) = BackupFile.decode(
            """{"format":"nlauncher-backup","formatVersion":1,"settings":{"home":$home}}""".encodeToByteArray(),
        ).let { read -> (read as BackupRead.Read).backup }

        val old = """{"showClock":true,$items}"""
        assertEquals(restore(old).settings, restore(old).settings)
        assertEquals(1, restore(old).settings.home.clocks().size)
        assertEquals("the clock it adds hides no entry it lost", 0, restore(old).leftOutEntries)
        val damaged = """{"showClock":true,"widgets":[{"appWidgetId":"broken","provider":"a/.W"}]}"""
        assertEquals(1, restore(damaged).leftOutEntries)
        assertEquals(0, restore("""{"showClock":false,$items}""").settings.home.clocks().size)

        val removed = HomeGrid.removing(upgraded, HomeItemKey.Widget(upgraded.clock().appWidgetId))
        val saved = BackupFile.encode(LauncherSettings(home = removed), createdAtMs = 1, appVersion = "1")
        assertEquals(emptyList<PlacedWidget>(), (BackupFile.decode(saved) as BackupRead.Read).backup.settings.home.clocks())
    }

    @Test
    fun `a new install starts with the clock across the top of the first page`() {
        val home = LauncherSettingsSerializer.defaultValue.home
        assertEquals(CellRect(0, 0, spanX = HomeLayout().columns, spanY = 1), home.clock().rect())
        assertEquals(listOf(home.clock()), home.widgets)
        assertEquals(home, reread(home))
    }

    @Test
    fun `an item stored in the header row makes way for the clock and is kept`() {
        val home = read("""{"showClock":true,"showMedia":false,"tiles":[{"kind":"App","page":0,"x":0,"y":0,"appId":"a"}]}""")
        assertEquals(CellRect(0, 0, spanX = 4, spanY = 1), home.clock().rect())
        assertEquals(1, home.tiles!!.single().y)
    }

    @Test
    fun `the clock grows over the media card's row by taking the card down with it, and back`() {
        val id = upgraded.clock().appWidgetId
        assertSame("the row below the card is taken", upgraded, HomeGrid.resizingWidget(upgraded, id, 5, 2))

        val roomy = read("""{"showClock":true,"showMedia":true}""")
        val clock = roomy.clock().appWidgetId
        val tall = HomeGrid.resizingWidget(roomy, clock, 4, 2)
        assertEquals(CellRect(0, 0, spanX = 4, spanY = 2), tall.clock().rect())
        assertEquals(2, HomeGrid.reservedRow(tall))
        assertEquals(tall, reread(tall))

        val removed = HomeGrid.removing(tall, HomeItemKey.Widget(clock))
        assertEquals("Undo puts it back as it was", tall, HomeGrid.restoringWidget(removed, tall.clock()))
        assertEquals(roomy, HomeGrid.resizingWidget(tall, clock, 4, 1))
    }

    @Test
    fun `the card turned on again is still under a clock that grew while it was off`() {
        val off = read("""{"showClock":true,"showMedia":false}""")
        val on = HomeGrid.resizingWidget(off, off.clock().appWidgetId, 4, 2).copy(showMedia = true)
        assertEquals(on, on.normalized(emptyList()))
        assertEquals(2, HomeGrid.reservedRow(on))
    }

    @Test
    fun `the rows the clock leaves take any item and the card's row takes none`() {
        val removed = HomeGrid.removing(upgraded, HomeItemKey.Widget(upgraded.clock().appWidgetId))
        val app = HomeItemKey.App("a")
        assertEquals(0, HomeGrid.moving(removed, app, page = 0, x = 3, y = 0).tiles!!.first { tile -> tile.appId == "a" }.y)
        assertSame(removed, HomeGrid.moving(removed, app, page = 0, x = 3, y = 1))
        assertNull(HomeGrid.reservedRow(removed.copy(showMedia = false)))
    }

    @Test
    fun `a removed clock is added back across the page, one row tall`() {
        val removed = HomeGrid.removing(upgraded, HomeItemKey.Widget(upgraded.clock().appWidgetId))
        val back = HomeGrid.addingBuiltin(removed, BuiltinWidgetKind.Clock) as HomeResult.Placed
        assertEquals(CellRect(0, 0, spanX = 5, spanY = 1), back.home.clock().rect())
    }

    @Test
    fun `a clock across the grid stays across it when the columns change, and a narrower one keeps its width`() {
        val home = read("""{"showClock":true}""")
        for (columns in HomeLayout.MIN_COLUMNS..HomeLayout.MAX_COLUMNS) {
            val changed = (HomeGrid.withGrid(home, columns, rows = 4) as HomeResult.Placed).home
            assertEquals(CellRect(0, 0, spanX = columns, spanY = 1), changed.clock().rect())
        }
        val narrow = HomeGrid.resizingWidget(home, home.clock().appWidgetId, 2, 1)
        assertEquals(2, (HomeGrid.withGrid(narrow, 6, rows = 5) as HomeResult.Placed).home.clock().spanX)
    }

    @Test
    fun `an app put on Home first fills the clock's old row only once the clock is gone`() {
        val home = read("""{"showClock":true,"showMedia":true}""")
        assertEquals(CellRect(0, 2), (HomeGrid.addingApp(home, "x") as HomeResult.Placed).rect)
        val removed = HomeGrid.removing(home, HomeItemKey.Widget(home.clock().appWidgetId))
        assertEquals(CellRect(0, 0), (HomeGrid.addingApp(removed, "x") as HomeResult.Placed).rect)
    }
}
