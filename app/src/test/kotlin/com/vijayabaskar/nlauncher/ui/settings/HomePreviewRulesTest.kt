package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePreviewRulesTest {
    private val noMedia = HomeSettings(showMedia = false, layout = HomeLayout(columns = 4, rows = 4))

    private fun app(id: String, page: Int = 0, x: Int = 0, y: Int = 0) = HomeTile(TileKind.App, page, x, y, appId = id)

    private fun clock(page: Int = 0, y: Int = 0) =
        PlacedWidget(-1, PlacedWidget.builtinProvider(BuiltinWidgetKind.Clock), page = page, x = 0, y = y, spanX = 4)

    @Test
    fun aClockOnTheFirstPageNeedsNoStandIn() {
        assertNull(standInClockRow(noMedia.copy(widgets = listOf(clock(y = 2)))))
    }

    @Test
    fun aHomeWithoutAClockGetsOneInItsTopmostEmptyRow() {
        assertEquals(0, standInClockRow(noMedia))
        assertEquals(1, standInClockRow(noMedia.copy(widgets = listOf(clock(page = 1)), tiles = listOf(app("a")))))
        assertEquals(2, standInClockRow(noMedia.copy(showMedia = true, mediaRow = 0, tiles = listOf(app("a", x = 3, y = 1)))))
    }

    @Test
    fun aFullPageGetsNoStandInClock() {
        val tall = PlacedWidget(5, "app/widget", page = 0, x = 1, y = 0, spanX = 1, spanY = 4)

        assertNull(standInClockRow(noMedia.copy(widgets = listOf(tall))))
    }

    @Test
    fun onlyWhatTheGridHasACellForIsShown() {
        val home = noMedia.copy(
            tiles = listOf(app("in", x = 3, y = 3), app("right", x = 4), app("below", y = 4), app("next", page = 1), app("dock", HomeTile.DOCK_PAGE, x = 1)),
            widgets = listOf(clock(), clock().copy(appWidgetId = -2, x = PlacedWidget.UNPLACED, y = PlacedWidget.UNPLACED)),
        )

        assertEquals(listOf("in"), previewTiles(home, page = 0).map { tile -> tile.appId })
        assertEquals(listOf("dock"), previewTiles(home, HomeTile.DOCK_PAGE).map { tile -> tile.appId })
        assertEquals(listOf(-1), firstPageWidgets(home).map { widget -> widget.appWidgetId })
    }

    @Test
    fun theAppearancePreviewTakesOneFolderThenDockAppsThenPageApps() {
        fun folder(id: String, x: Int) = HomeTile(TileKind.Folder, 0, x, 1, folder = HomeFolder(id, appIds = listOf("a", "b")))
        val home = noMedia.copy(
            tiles = listOf(app("page", x = 0, y = 1), folder("one", x = 1), folder("two", x = 2), app("dock2", HomeTile.DOCK_PAGE, x = 2), app("dock1", HomeTile.DOCK_PAGE, x = 0)),
        )

        assertEquals(listOf("one", "dock1", "dock2", "page"), appearancePreviewOrder(home).map { tile -> tile.folder?.id ?: tile.appId })
    }
}
