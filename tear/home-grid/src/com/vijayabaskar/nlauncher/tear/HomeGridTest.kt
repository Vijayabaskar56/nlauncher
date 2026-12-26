package com.vijayabaskar.nlauncher.tear

import com.vijayabaskar.nlauncher.homegrid.GridSpec
import com.vijayabaskar.nlauncher.homegrid.normalized
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import dev.tear.host.Choice
import dev.tear.host.GenDesc
import dev.tear.host.HostCtx
import dev.tear.host.Sent
import dev.tear.host.TearHostApp
import dev.tear.host.TearTest
import dev.tear.host.World
import dev.tear.host.assertCond
import dev.tear.host.g
import dev.tear.host.json.JsonObject
import dev.tear.host.json.JsonValue
import dev.tear.host.json.asArray
import dev.tear.host.json.asBool
import dev.tear.host.json.asString
import dev.tear.host.json.jsonStr
import dev.tear.host.wire.TestInfo

private val APPS = (0..5).map { jsonStr("app$it") }

private fun op(name: String, vararg fields: Pair<String, GenDesc>): GenDesc =
    g.objectOf("op" to g.constant(name), *fields)

/**
 * The home grid driven by sequences of edits a user can make. After every edit the stored home
 * must keep every item it had (bar the one removed), on a page that exists, inside the page's
 * cells, with no two items overlapping, and must read back unchanged on the next start.
 */
class HomeGridTest : TearTest<Unit> {
    override fun info(): TestInfo = TestInfo(
        id = "home-grid",
        description = "HomeGrid edits keep every item placed, in bounds and stable",
        maxSteps = 20,
        hosts = listOf("home"),
    )

    override fun hosts(): Map<String, (HostCtx) -> TearHostApp> = mapOf("home" to { _ -> HomeGridHost() })

    override fun state() = Unit

    /**
     * Item indices are drawn from the current layout, so every edit names a real item. Ops named
     * in HOME_GRID_SKIP (comma-separated) are left out, to explore past a known failure.
     */
    override fun choices(w: World<Unit>): List<Choice> {
        val home = w.app<HomeGridHost>("home").home
        val tiles = home.tiles.orEmpty().size
        val folders = home.tiles.orEmpty().count { it.kind == TileKind.Folder }
        val widgets = home.widgets.size
        val items = tiles + widgets
        val out = mutableListOf(
            Choice.generated("addApp", op("addApp", "app" to g.element(APPS), "page" to g.int(0, 2)), 3),
            Choice.generated(
                "addWidget",
                op("addWidget", "id" to g.int(1, 3), "spanX" to g.int(1, 4), "spanY" to g.int(1, 4), "page" to g.int(0, 2)),
                2,
            ),
            Choice.generated("toggleMedia", op("toggleMedia")),
            Choice.generated("addClock", op("addClock", "page" to g.int(0, 2))),
            Choice.generated("grid", op("grid", "columns" to g.int(3, 6), "rows" to g.int(4, 7)), 2),
            Choice.generated("addPage", op("addPage")),
            Choice.generated("removePage", op("removePage", "page" to g.int(1, 3))),
        )
        if (items > 0) {
            out += Choice.generated(
                "move",
                op("move", "item" to g.int(0, items - 1), "page" to g.int(-1, 2), "x" to g.int(0, 4), "y" to g.int(0, 4)),
                4,
            )
            out += Choice.generated("remove", op("remove", "item" to g.int(0, items - 1)))
        }
        if (tiles > 0) {
            out += Choice.generated("tileToDock", op("tileToDock", "tile" to g.int(0, tiles - 1)), 2)
            out += Choice.generated("tileToPage", op("tileToPage", "tile" to g.int(0, tiles - 1)), 2)
        }
        if (tiles > 1) {
            out += Choice.generated("drop", op("drop", "dragged" to g.int(0, tiles - 1), "target" to g.int(0, tiles - 1)), 4)
        }
        if (widgets > 0) {
            out += Choice.generated(
                "resize",
                op("resize", "widget" to g.int(0, widgets - 1), "spanX" to g.int(0, 5), "spanY" to g.int(0, 5)),
                2,
            )
        }
        if (folders > 0) {
            val folder = "folder" to g.int(0, folders - 1)
            val member = "member" to g.int(0, 1)
            out += Choice.generated("resizeFolder", op("resizeFolder", folder, "span" to g.int(1, 2)), 4)
            out += Choice.generated("removeFromFolder", op("removeFromFolder", folder, member))
            out += Choice.generated(
                "folderOut",
                op("folderOut", folder, member, "page" to g.int(-1, 2), "x" to g.int(0, 4), "y" to g.int(0, 4)),
                4,
            )
            out += Choice.generated("memberToDock", op("memberToDock", folder, member), 2)
            out += Choice.generated("memberToPage", op("memberToPage", folder, member), 2)
        }
        val skip = System.getenv("HOME_GRID_SKIP").orEmpty().split(',').map(String::trim).toSet()
        return out.filterNot { (it as Choice.Generated).name in skip }
    }

    override fun act(w: World<Unit>, action: JsonValue) {
        w.send("home", action)
    }

    override fun reply(w: World<Unit>, sent: Sent, reply: JsonValue) {
        val r = reply as JsonObject
        val lostApps = r["lostApps"]?.asArray?.items.orEmpty()
        val lostWidgets = r["lostWidgets"]?.asArray?.items.orEmpty()
        assertCond(lostApps.isEmpty(), "keeps-apps", "lost apps $lostApps")
        assertCond(lostWidgets.isEmpty(), "keeps-widgets", "lost widgets $lostWidgets")
        offered(w, r)
        assertCond(
            r["readMoved"]?.asBool != true,
            "edit-writes-a-stable-home",
            "the read after this edit moved items.\n  written: ${r["written"]?.asString}\n  read:    ${r["read"]?.asString}",
        )
    }

    private fun offered(w: World<Unit>, r: JsonObject) {
        assertCond(
            r["offeredButUnchanged"]?.asBool != true,
            "offered-move-moves",
            "the UI offered this move but it changed nothing: ${r["before"]?.asString}",
        )
    }

    override fun check(w: World<Unit>) {
        val app = w.app<HomeGridHost>("home")
        app.lastOutcome?.let { w.collect(it) }
        val home = app.home
        checkLayout(home)
        assertCond(home.normalized(emptyList()) == home, "reads-back-unchanged", "a second read moves items: $home")
    }
}

/** Every item sits on an existing page, inside its cells, with no overlap. */
internal fun checkLayout(home: HomeSettings) {
    val spec = GridSpec.of(home)
    assertCond(home.pageCount in 1..HomeSettings.MAX_PAGES, "page-count", "pageCount ${home.pageCount}")
    val cells = mutableMapOf<Pair<Int, Pair<Int, Int>>, String>()
    fun claim(name: String, page: Int, x: Int, y: Int, spanX: Int, spanY: Int) {
        assertCond(x >= 0 && y >= 0, "placed", "$name is unplaced at page $page ($x,$y)")
        if (page == HomeTile.DOCK_PAGE) {
            assertCond(y == 0 && spanY == 1 && x + spanX <= spec.columns, "in-bounds", "$name outside the dock at ($x,$y)")
        } else {
            assertCond(page in 0 until home.pageCount, "on-a-page", "$name on page $page of ${home.pageCount}")
            assertCond(
                spec.takesRows(page, y, spanY) && x + spanX <= spec.columns,
                "in-bounds",
                "$name at page $page ($x,$y) ${spanX}x$spanY outside ${spec.columns}x${spec.rows} or on the reserved row ${spec.reservedRow}",
            )
        }
        for (cx in x until x + spanX) for (cy in y until y + spanY) {
            val other = cells.put(page to (cx to cy), name)
            assertCond(other == null, "no-overlap", "$name overlaps $other at page $page ($cx,$cy)")
        }
    }
    home.tiles.orEmpty().forEach { tile ->
        val name = if (tile.kind == TileKind.App) "app ${tile.appId}" else "folder ${tile.folder?.appIds}"
        claim(name, tile.page, tile.x, tile.y, tile.spanX, tile.spanY)
        assertCond(tile.spanX == 1 && tile.spanY == 1 || tile.isLargeFolder, "tile-size", "$name is ${tile.spanX}x${tile.spanY}")
        if (tile.kind == TileKind.Folder) {
            assertCond((tile.folder?.appIds?.size ?: 0) >= 2, "folder-size", "$name has under 2 apps")
        }
    }
    home.widgets.forEach { widget: PlacedWidget ->
        claim("widget ${widget.appWidgetId}", widget.page, widget.x, widget.y, widget.spanX, widget.spanY)
    }
}
