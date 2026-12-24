package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.SettingsJson
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMigrationTest {
    @Test
    fun `a legacy home seeds the dock and lays full-width widgets out below the clock and media card`() {
        val settings = SettingsJson.decode(
            """
            {"favoriteApps":["a","b","c","d","e"],
             "home":{"widgets":[{"appWidgetId":1,"provider":"one/.Widget","heightDp":160},
                                {"appWidgetId":2,"provider":"two/.Widget","heightDp":240}]}}
            """.trimIndent(),
        )

        assertEquals(listOf("a", "b", "c", "d", "e"), settings.favoriteApps)
        val tiles = settings.home.tiles!!
        val dock = tiles.filter { tile -> tile.page == HomeTile.DOCK_PAGE }
        assertEquals(listOf("a", "b", "c", "d"), dock.map { tile -> tile.appId })
        assertEquals(listOf(0, 1, 2, 3), dock.map { tile -> tile.x })
        assertTrue(dock.all { tile -> tile.y == 0 && tile.kind == TileKind.App })
        assertEquals(0, tiles.count { tile -> tile.page >= 0 })

        val widgets = settings.home.widgets.filterNot(PlacedWidget::isBuiltin)
        assertEquals(listOf(1, 2), widgets.map { widget -> widget.appWidgetId })
        val first = widgets[0]
        assertEquals(0, first.page)
        assertEquals(0, first.x)
        assertEquals(2, first.y)
        assertEquals(4, first.spanX)
        assertEquals(2, first.spanY)
        assertEquals(160, first.heightDp)

        val second = widgets[1]
        assertEquals(1, second.page)
        assertEquals(0, second.x)
        assertEquals(0, second.y)
        assertEquals(4, second.spanX)
        assertEquals(3, second.spanY)
        assertEquals(2, settings.home.pageCount)
    }

    @Test
    fun `legacy widgets spill through new pages without being lost`() {
        val home = HomeSettings(
            showClock = false,
            showMedia = false,
            layout = HomeLayout(columns = 4, rows = 4),
            tiles = emptyList(),
            widgets = listOf(
                PlacedWidget(1, "a/.One", heightDp = 160),
                PlacedWidget(2, "b/.Two", heightDp = 160),
                PlacedWidget(3, "c/.Three", heightDp = 160),
            ),
        )

        val normalized = home.normalized(emptyList())

        assertEquals(listOf(1, 2, 3), normalized.widgets.map { widget -> widget.appWidgetId })
        assertEquals(listOf(0, 0, 1), normalized.widgets.map { widget -> widget.page })
        assertEquals(listOf(0, 2, 0), normalized.widgets.map { widget -> widget.y })
        assertEquals(2, normalized.pageCount)
        assertTrue(normalized.widgets.all { widget -> widget.spanX == 4 && widget.spanY == 2 })
    }

    @Test
    fun `an explicit empty tiles array is never seeded from favourites`() {
        val home = HomeSettings(tiles = emptyList()).normalized(listOf("a", "b", "c"))

        assertEquals(emptyList<HomeTile>(), home.tiles)
    }

    @Test
    fun `missing tiles become an empty dock when there are no favourites to seed it with`() {
        assertEquals(emptyList<HomeTile>(), HomeSettings().normalized(emptyList()).tiles)
        assertEquals(emptyList<HomeTile>(), HomeSettings().normalized(listOf(" ", "")).tiles)
    }

    @Test
    fun `an old document with eight full-height widgets keeps every widget`() {
        val widgets = (1..8).joinToString(",") { id ->
            """{"appWidgetId":$id,"provider":"p/.W$id","heightDp":640}"""
        }
        val settings = SettingsJson.decode("""{"home":{"widgets":[$widgets]}}""")
        val hosted = settings.home.widgets.filterNot(PlacedWidget::isBuiltin)

        assertEquals((1..8).toList(), hosted.map { widget -> widget.appWidgetId })
        assertEquals(7, hosted.count { widget -> widget.x >= 0 })
        val unplaced = settings.home.widgets.single { widget -> widget.x == PlacedWidget.UNPLACED }
        assertEquals(8, unplaced.appWidgetId)
        val once = settings.home.normalized(emptyList())
        assertEquals(once, once.normalized(emptyList()))
    }

    @Test
    fun `an old document with sixteen two-row widgets keeps every widget`() {
        val widgets = (1..16).joinToString(",") { id ->
            """{"appWidgetId":$id,"provider":"p/.W$id","heightDp":160}"""
        }
        val settings = SettingsJson.decode("""{"home":{"widgets":[$widgets]}}""")
        val hosted = settings.home.widgets.filterNot(PlacedWidget::isBuiltin)

        assertEquals((1..16).toList(), hosted.map { widget -> widget.appWidgetId })
        assertEquals(15, hosted.count { widget -> widget.x >= 0 })
        val unplaced = settings.home.widgets.single { widget -> widget.x == PlacedWidget.UNPLACED }
        assertEquals(16, unplaced.appWidgetId)
        val once = settings.home.normalized(emptyList())
        assertEquals(once, once.normalized(emptyList()))
    }

    @Test
    fun `legacy rows turn heights into rows and the resize sync is the inverse`() {
        assertEquals(1, legacyRows(56, rows = 5))
        assertEquals(2, legacyRows(160, rows = 5))
        assertEquals(6, legacyRows(640, rows = 7))
        assertEquals(5, legacyRows(640, rows = 5))

        for (span in 1..6) {
            assertEquals(span, legacyRows(syncedHeightDp(span), rows = 7))
        }
        assertEquals(110, syncedHeightDp(1))
        assertEquals(228, syncedHeightDp(2))
        assertEquals(582, syncedHeightDp(5))
        assertEquals(640, syncedHeightDp(6))
    }
}
