package com.vijayabaskar.nlauncher.ui.home

import com.vijayabaskar.nlauncher.apps.shortcutTileId
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What letting go would do, which the preview, the haptics and the drop itself all follow. */
class DropOutcomeTest {
    private val shortcut = shortcutTileId("com.example.maps", "home", 0)

    private fun app(id: String, x: Int, y: Int = 1, page: Int = 0) =
        HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = id)

    private fun folder(id: String, x: Int, vararg apps: String) = HomeTile(
        kind = TileKind.Folder,
        page = 0,
        x = x,
        y = 1,
        folder = HomeFolder(id = id, title = null, appIds = apps.toList()),
    )

    private fun widget(id: Int, x: Int, y: Int) = PlacedWidget(
        appWidgetId = id,
        provider = "com.example/.Widget",
        heightDp = 176,
        page = 0,
        x = x,
        y = y,
        spanX = 2,
        spanY = 2,
    )

    /** Row 1 holds a, b, the folder f and the shortcut; the widget covers (0, 3) to (1, 4); d1 is docked. */
    private val home = HomeSettings(
        showClock = true,
        showMedia = false,
        pageCount = 2,
        layout = HomeLayout(columns = 4, rows = 6, iconScalePercent = 100, showLabels = true),
        tiles = listOf(
            app("a", 0),
            app("b", 1),
            folder("f", 2, "m1", "m2", "m3"),
            app(shortcut, 3),
            app("d1", 0, 0, HomeTile.DOCK_PAGE),
        ),
        widgets = listOf(widget(7, 0, 3)),
    )

    private fun cell(x: Int, y: Int, page: Int = 0) = DropTarget.Cell(page, x, y)

    private fun app(id: String) = HomeItemKey.App(id)

    private fun outcome(key: HomeItemKey, target: DropTarget, from: String? = null) = dropOutcome(home, key, from, target)

    @Test
    fun `an empty cell or dock slot takes a tile`() {
        assertEquals(DropOutcome.Accepted(), outcome(app("a"), cell(3, 5)))
        assertEquals(DropOutcome.Accepted(), outcome(app("a"), cell(0, 0, page = 1)))
        assertEquals(DropOutcome.Accepted(), outcome(app("a"), DropTarget.Dock(2)))
        assertEquals(DropOutcome.Accepted(), outcome(HomeItemKey.Folder("f"), cell(2, 2)))
        assertEquals(DropOutcome.Accepted(), outcome(HomeItemKey.Widget(7), cell(1, 3)))
    }

    @Test
    fun `an app joins the app or folder it is dropped on`() {
        assertEquals(DropOutcome.Accepted(joins = app("b")), outcome(app("a"), cell(1, 1)))
        assertEquals(DropOutcome.Accepted(joins = HomeItemKey.Folder("f")), outcome(app("a"), cell(2, 1)))
        assertEquals(DropOutcome.Accepted(joins = app("b")), outcome(app("m1"), cell(1, 1), from = "f"))
    }

    @Test
    fun `what cannot make a folder is refused, never swapped`() {
        assertEquals("a folder on an app", DropOutcome.Refused, outcome(HomeItemKey.Folder("f"), cell(0, 1)))
        assertEquals("a shortcut on an app", DropOutcome.Refused, outcome(app(shortcut), cell(0, 1)))
        assertEquals("an app on a shortcut", DropOutcome.Refused, outcome(app("a"), cell(3, 1)))
        assertEquals("an app on a widget", DropOutcome.Refused, outcome(app("a"), cell(1, 4)))
        assertEquals("a widget on an app", DropOutcome.Refused, outcome(HomeItemKey.Widget(7), cell(0, 1)))
        assertEquals("a widget on the dock", DropOutcome.Refused, outcome(HomeItemKey.Widget(7), DropTarget.Dock(2)))
        assertEquals("a taken dock slot", DropOutcome.Refused, outcome(app("a"), DropTarget.Dock(0)))
        assertEquals("the clock's row", DropOutcome.Refused, outcome(app("a"), cell(0, 0)))
        assertEquals("nowhere", DropOutcome.Refused, outcome(app("a"), DropTarget.None))
    }

    @Test
    fun `an item over its own place is only put back`() {
        assertEquals(DropOutcome.PutBack, outcome(app("a"), cell(0, 1)))
        assertEquals(DropOutcome.PutBack, outcome(app("d1"), DropTarget.Dock(0)))
        assertEquals(DropOutcome.PutBack, outcome(HomeItemKey.Widget(7), cell(0, 3)))
        assertEquals("a member over its own folder", DropOutcome.PutBack, outcome(app("m1"), cell(2, 1), from = "f"))
    }

    @Test
    fun `an accepted drop changes the layout and any other leaves it alone`() {
        val merged = homeAfterDrop(home, app("a"), null, cell(1, 1), newFolderId = "new")
        val made = merged.tiles.orEmpty().single { tile -> tile.folder?.id == "new" }
        assertEquals(listOf("b", "a"), made.folder?.appIds)
        val fromFolder = homeAfterDrop(home, app("m1"), "f", cell(1, 1), newFolderId = "new")
        assertEquals("a member's new folder is named by the caller too", 1, fromFolder.tiles.orEmpty().count { it.folder?.id == "new" })
        assertEquals(home, homeAfterDrop(home, app("a"), null, cell(3, 1), newFolderId = "new"))
        assertEquals(home, homeAfterDrop(home, app("a"), null, cell(0, 1), newFolderId = "new"))
        assertEquals(home, homeAfterDrop(home, app("a"), null, DropTarget.Bar(DragBarAction.Remove), newFolderId = "new"))
    }

    @Test
    fun `no run of drops ever loses or overlaps an item`() {
        for (seed in 0 until 40) {
            val random = Random(seed)
            var current = home
            repeat(60) { step ->
                val tiles = current.tiles.orEmpty()
                val (key, from) = when (val pick = random.nextInt(tiles.size + current.widgets.size + 1)) {
                    in tiles.indices -> tiles[pick].let { tile ->
                        (tile.folder?.let { folder -> HomeItemKey.Folder(folder.id) } ?: app(tile.appId!!)) to null
                    }
                    else -> tiles.firstNotNullOfOrNull { tile -> tile.folder }
                        ?.takeIf { random.nextBoolean() }
                        ?.let { folder -> app(folder.appIds.random(random)) to folder.id }
                        ?: (HomeItemKey.Widget(7) to null)
                }
                // Off the grid on every side too: a finger can be anywhere.
                val target = when (random.nextInt(8)) {
                    0 -> DropTarget.None
                    1 -> DropTarget.Dock(random.nextInt(-1, 6))
                    else -> cell(random.nextInt(-1, 5), random.nextInt(-1, 7), random.nextInt(0, 3))
                }
                val after = homeAfterDrop(current, key, from, target, newFolderId = "new-$seed-$step")
                assertTrue("seed $seed step $step: $key on $target", HomeGrid.keepsEveryItem(current, after))
                assertEquals(
                    "seed $seed step $step: the preview and the drop agree for $key on $target",
                    dropOutcome(current, key, from, target) is DropOutcome.Accepted,
                    after != current,
                )
                current = after
            }
            assertTrue("seed $seed", HomeGrid.keepsEveryItem(home, current))
        }
    }
}
