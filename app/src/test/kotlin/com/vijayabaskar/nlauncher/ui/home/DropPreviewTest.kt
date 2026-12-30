package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.GridPlacement
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.HomeReflow
import com.vijayabaskar.nlauncher.homegrid.normalized
import com.vijayabaskar.nlauncher.homegrid.overlaps
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reflow preview the page draws while a finger holds an item, and the arrangement written
 * when it is let go, must be the same arrangement.
 */
class DropPreviewTest {
    private fun app(id: String, x: Int, y: Int) =
        HomeTile(kind = TileKind.App, page = 0, x = x, y = y, appId = id)

    private fun widget(id: Int, x: Int, y: Int, spanX: Int = 2, spanY: Int = 2) = PlacedWidget(
        appWidgetId = id,
        provider = "com.example/.Widget",
        heightDp = 176,
        page = 0,
        x = x,
        y = y,
        spanX = spanX,
        spanY = spanY,
    )

    private val home = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = 1,
        layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = true),
        tiles = listOf(
            app("chrome", 0, 0),
            app("maps", 1, 0),
            HomeTile(
                kind = TileKind.Folder,
                page = 0,
                x = 2,
                y = 0,
                folder = HomeFolder(id = "f", title = null, appIds = listOf("m1", "m2", "m3")),
            ),
            app("files", 3, 0),
            app("notes", 0, 1),
        ),
        widgets = listOf(widget(7, 1, 2)),
    ).normalized(emptyList())

    private fun dropKey(key: HomeItemKey, target: DropTarget): HomeSettings =
        homeAfterDrop(home, key, null, target, newFolderId = "new")

    private fun committedPlacements(after: HomeSettings): Map<HomeItemKey, GridPlacement> =
        homePlacements(after)

    @Test
    fun `a widget dragged onto an app previews the same arrangement the drop commits`() {
        val target = DropTarget.Cell(page = 0, x = 1, y = 0)
        val preview = dropPreviewPlacements(home, HomeItemKey.Widget(7), null, target, newFolderId = "new")!!
        val committed = committedPlacements(dropKey(HomeItemKey.Widget(7), target))

        assertEquals(GridPlacement(0, com.vijayabaskar.nlauncher.homegrid.CellRect(1, 0, 2, 2)), preview[HomeItemKey.Widget(7)])
        for ((key, placement) in preview) {
            assertEquals("$key is drawn where the drop puts it", placement, committed[key])
        }
        val widgetRect = com.vijayabaskar.nlauncher.homegrid.CellRect(1, 0, 2, 2)
        for (key in listOf(HomeItemKey.App("maps"), HomeItemKey.Folder("f"))) {
            assertTrue(
                "$key was pushed out of the target",
                preview[key] != homePlacements(home)[key] && !preview[key]!!.rect.overlaps(widgetRect),
            )
        }
    }

    @Test
    fun `a folder dragged onto an app previews the same arrangement the drop commits`() {
        val target = DropTarget.Cell(page = 0, x = 0, y = 0)
        val preview = dropPreviewPlacements(home, HomeItemKey.Folder("f"), null, target, newFolderId = "new")!!
        val committed = committedPlacements(dropKey(HomeItemKey.Folder("f"), target))
        for ((key, placement) in preview) {
            assertEquals("$key is drawn where the drop puts it", placement, committed[key])
        }
    }

    @Test
    fun `an app dropped on an app previews the folder at the target cell and nothing else moves`() {
        val target = DropTarget.Cell(page = 0, x = 1, y = 0)
        val preview = dropPreviewPlacements(home, HomeItemKey.App("chrome"), null, target, newFolderId = "new")!!
        val committed = dropKey(HomeItemKey.App("chrome"), target)
        // The dragged app is in the folder at the target cell; the target app's tile is drawn
        // there until the write turns it into the folder.
        assertEquals(
            GridPlacement(0, com.vijayabaskar.nlauncher.homegrid.CellRect(1, 0)),
            preview[HomeItemKey.App("chrome")],
        )
        val folder = committed.tiles.orEmpty().single { tile -> tile.folder?.id == "new" }
        assertEquals(1 to 0, folder.x to folder.y)
        for ((key, placement) in preview) {
            if (key == HomeItemKey.App("chrome") || key == HomeItemKey.App("maps")) continue
            assertEquals("$key stays where it was", homePlacements(home)[key], placement)
        }
    }

    @Test
    fun `resizing a widget previews the same arrangement the resize commits`() {
        val resized = HomeReflow.resize(home, HomeItemKey.Widget(7), spanX = 3, spanY = 2)!!
        val preview = resizePreviewPlacements(home, HomeItemKey.Widget(7), spanX = 3, spanY = 2)!!
        val committed = homePlacements(resized)
        for ((key, placement) in preview) {
            assertEquals("$key is drawn where the resize puts it", committed[key], placement)
        }
        assertEquals(3, resized.widgets.single().spanX)
    }

    @Test
    fun `an accepted reflow drop writes exactly what was previewed`() {
        val targets = listOf(
            DropTarget.Cell(0, 0, 0),
            DropTarget.Cell(0, 1, 0),
            DropTarget.Cell(0, 2, 0),
            DropTarget.Cell(0, 3, 0),
            DropTarget.Cell(0, 0, 1),
            DropTarget.Cell(0, 1, 1),
            DropTarget.Cell(0, 2, 1),
            DropTarget.Cell(0, 3, 1),
            DropTarget.Cell(0, 0, 3),
            DropTarget.Cell(0, 2, 3),
        )
        val keys = homePlacements(home).keys
        for (key in keys) {
            for (target in targets) {
                val preview = dropPreviewPlacements(home, key, null, target, newFolderId = "new")
                val outcome = dropOutcome(home, key, null, target)
                val committed = homeAfterDrop(home, key, null, target, newFolderId = "new")
                if (outcome is DropOutcome.Accepted) {
                    val drawn = preview ?: homePlacements(home)
                    if (outcome.joins != null) continue
                    val committedPlacements = homePlacements(committed)
                    for ((itemKey, placement) in drawn) {
                        if (itemKey == key) continue
                        if (committedPlacements.containsKey(itemKey)) {
                            assertEquals("$key on $target moves $itemKey", placement, committedPlacements[itemKey])
                        }
                    }
                } else if (outcome !is DropOutcome.PutBack) {
                    assertTrue("$key on $target is refused", committed == home)
                }
            }
        }
    }
}
