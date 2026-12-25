package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.widgets.WidgetCells
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltinWidgetGridTest {
    private fun home(
        layout: HomeLayout = HomeLayout(columns = 4, rows = 5),
        showClock: Boolean = false,
        showMedia: Boolean = false,
        pageCount: Int = 1,
        tiles: List<HomeTile> = emptyList(),
        widgets: List<PlacedWidget> = emptyList(),
    ): HomeSettings = HomeSettings(
        showClock = showClock,
        showMedia = showMedia,
        pageCount = pageCount,
        layout = layout,
        tiles = tiles,
        widgets = widgets,
    )

    private fun builtin(kind: BuiltinWidgetKind, id: Int, x: Int = 0, y: Int = 0, spanX: Int = 2, spanY: Int = 2, page: Int = 0) =
        PlacedWidget(
            appWidgetId = id,
            provider = PlacedWidget.builtinProvider(kind),
            page = page,
            x = x,
            y = y,
            spanX = spanX,
            spanY = spanY,
        )

    private fun placed(result: HomeResult): HomeResult.Placed {
        assertTrue("expected Placed, was $result", result is HomeResult.Placed)
        return result as HomeResult.Placed
    }

    @Test
    fun `every kind's spans are ordered and its minimum fits the smallest page`() {
        // The smallest grid is 3 columns by 4 rows, and page 0 can keep its second row for the media card.
        for (kind in BuiltinWidgetKind.entries) {
            val spec = BuiltinWidgetSpecs.of(kind)
            assertTrue("$kind min ≤ default", spec.min.columns <= spec.default.columns && spec.min.rows <= spec.default.rows)
            assertTrue("$kind default ≤ max", spec.default.columns <= spec.max.columns && spec.default.rows <= spec.max.rows)
            assertTrue("$kind min fits 3 columns", spec.min.columns <= HomeLayout.MIN_COLUMNS)
            assertTrue("$kind min fits 2 rows", spec.min.rows <= HomeLayout.MIN_ROWS - 2)
        }
    }

    @Test
    fun `a built-in widget is added at its default span with a new negative id`() {
        val start = home(widgets = listOf(builtin(BuiltinWidgetKind.Weather, id = -1, x = 0, y = 0)))
        val result = placed(HomeGrid.addingBuiltin(start, BuiltinWidgetKind.Music))
        val added = result.home.widgets.last()
        assertEquals(-2, added.appWidgetId)
        assertEquals(BuiltinWidgetKind.Music, added.builtinKind)
        val default = BuiltinWidgetSpecs.of(BuiltinWidgetKind.Music).default
        assertEquals(default, WidgetCells(added.spanX, added.spanY))
    }

    @Test
    fun `a built-in kind already on Home can be added again`() {
        val weather = builtin(BuiltinWidgetKind.Weather, id = -1, page = 1)
        val start = home(pageCount = 2, widgets = listOf(weather))
        assertTrue(HomeGrid.addingBuiltin(start, BuiltinWidgetKind.Weather, preferredPage = 0) is HomeResult.Placed)
    }

    @Test
    fun `a built-in widget shrinks toward its minimum when its default does not fit`() {
        // Clock and media take two of four rows, leaving 4 x 2; a column of apps leaves 3 x 2.
        val apps = (0 until 2).map { y -> HomeTile(kind = TileKind.App, page = 0, x = 3, y = 2 + y, appId = "a$y") }
        val start = home(layout = HomeLayout(columns = 4, rows = 4), showClock = true, showMedia = true, tiles = apps)
        val result = placed(HomeGrid.addingBuiltin(start, BuiltinWidgetKind.Calendar, preferredPage = 0))
        val added = result.home.widgets.last()
        assertEquals(0, result.page)
        assertEquals(3, added.spanX)
        assertEquals(2, added.spanY)
    }

    @Test
    fun `a default wider than the grid is clamped to the grid`() {
        val start = home(layout = HomeLayout(columns = 3, rows = 5))
        val added = placed(HomeGrid.addingBuiltin(start, BuiltinWidgetKind.Music)).home.widgets.single()
        assertEquals(3, added.spanX)
    }

    @Test
    fun `resizing a built-in widget keeps it within its kind's limits`() {
        val music = builtin(BuiltinWidgetKind.Music, id = -1, spanX = 4, spanY = 2)
        val spec = BuiltinWidgetSpecs.of(BuiltinWidgetKind.Music)
        val start = home(layout = HomeLayout(columns = 6, rows = 7), widgets = listOf(music))

        val tiny = HomeGrid.resizingWidget(start, -1, 1, 1).widgets.single()
        assertEquals(spec.min, WidgetCells(tiny.spanX, tiny.spanY))

        val huge = HomeGrid.resizingWidget(start, -1, 6, 7).widgets.single()
        assertEquals(spec.max, WidgetCells(huge.spanX, huge.spanY))
    }

    @Test
    fun `a built-in kind from a newer build resizes within the grid only`() {
        val unknown = PlacedWidget(appWidgetId = -1, provider = PlacedWidget.BUILTIN_PROVIDER_PREFIX + "clock2", spanX = 2, spanY = 2)
        val start = home(widgets = listOf(unknown))
        val resized = HomeGrid.resizingWidget(start, -1, 1, 1).widgets.single()
        assertEquals(1, resized.spanX)
        assertEquals(1, resized.spanY)
    }

    @Test
    fun `built-in widgets of every kind move and come off like hosted ones`() {
        val unknown = PlacedWidget(appWidgetId = -9, provider = PlacedWidget.BUILTIN_PROVIDER_PREFIX + "clock2", x = 0, y = 3, spanX = 2, spanY = 1)
        val notes = builtin(BuiltinWidgetKind.Notes, id = -2, x = 2, y = 0)
        val start = home(widgets = listOf(notes, unknown))

        val moved = HomeGrid.moving(start, HomeItemKey.Widget(-2), page = 0, x = 0, y = 0)
        assertEquals(0, moved.widgets.first { widget -> widget.appWidgetId == -2 }.x)
        val movedUnknown = HomeGrid.moving(start, HomeItemKey.Widget(-9), page = 0, x = 2, y = 3)
        assertEquals(2, movedUnknown.widgets.first { widget -> widget.appWidgetId == -9 }.x)

        val removed = HomeGrid.removing(start, HomeItemKey.Widget(-9))
        assertEquals(listOf(-2), removed.widgets.map { widget -> widget.appWidgetId })
    }

    @Test
    fun `undo brings a removed built-in back after another built-in took its id`() {
        val music = builtin(BuiltinWidgetKind.Music, id = -1, x = 0, y = 0, spanX = 4, spanY = 2)
        val afterRemove = HomeGrid.removing(home(widgets = listOf(music)), HomeItemKey.Widget(-1))
        val afterAdd = placed(HomeGrid.addingBuiltin(afterRemove, BuiltinWidgetKind.Favorites)).home
        // The id is free again, so the new widget takes it.
        assertEquals(listOf(-1), afterAdd.widgets.map { widget -> widget.appWidgetId })

        val restored = HomeGrid.restoringWidget(afterAdd, music)
        assertEquals(2, restored.widgets.size)
        assertEquals(2, restored.widgets.map { widget -> widget.appWidgetId }.toSet().size)
        val back = restored.widgets.single { widget -> widget.builtinKind == BuiltinWidgetKind.Music }
        assertNotEquals(-1, back.appWidgetId)
        assertTrue(back.appWidgetId < 0)
    }

    @Test
    fun `undo of a built-in that is still placed changes nothing`() {
        val music = builtin(BuiltinWidgetKind.Music, id = -1)
        val start = home(widgets = listOf(music))
        assertEquals(start, HomeGrid.restoringWidget(start, music))
    }

    @Test
    fun `the picker offers only kinds this build draws`() {
        assertEquals(
            listOf(BuiltinWidgetKind.Clock, BuiltinWidgetKind.Music, BuiltinWidgetKind.Calendar, BuiltinWidgetKind.Favorites, BuiltinWidgetKind.Weather, BuiltinWidgetKind.Notes),
            BuiltinWidgetSpecs.offered,
        )
    }
}
