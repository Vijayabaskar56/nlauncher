package com.vijayabaskar.nlauncher.tear

import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.GridSpec
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.homegrid.normalized
import com.vijayabaskar.nlauncher.homegrid.overlaps
import com.vijayabaskar.nlauncher.homegrid.rect
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.ui.home.DropTarget
import com.vijayabaskar.nlauncher.ui.home.HomeTileMoves
import com.vijayabaskar.nlauncher.ui.home.dropFromFolder
import dev.tear.host.HostError
import dev.tear.host.TearHostApp
import dev.tear.host.json.JsonObject
import dev.tear.host.json.JsonValue
import dev.tear.host.json.asInt
import dev.tear.host.json.asString
import dev.tear.host.json.jsonArr
import dev.tear.host.json.jsonBool
import dev.tear.host.json.jsonInt
import dev.tear.host.json.jsonObj
import dev.tear.host.json.jsonStr

/**
 * The home layout as the app keeps it: each action runs one HomeGrid edit on the stored home,
 * then the result is read back the way SettingsJson reads it (normalized), as the next start
 * would see it.
 *
 * Actions name existing items by index into the current tiles or widgets, never by folder id:
 * folder ids are random UUIDs, and a replay must pick the same item.
 */
class HomeGridHost : TearHostApp {
    /** A new install's home, whose clock is already a widget at the top of page 0. */
    var home: HomeSettings = HomeSettings(tiles = emptyList()).normalized(emptyList())
        private set

    /** "op:outcome" of the last action, for the run's coverage labels. */
    var lastOutcome: String? = null
        private set

    override fun act(action: JsonValue): JsonValue {
        val a = action as? JsonObject ?: throw HostError.defect("action is not an object")
        val op = a["op"]?.asString ?: throw HostError.defect("no op")
        val before = home
        val removed = mutableSetOf<String>()
        var outcome = "changed"
        var offered = false
        val written: HomeSettings = when (op) {
            "addApp" -> when (val r = HomeGrid.addingApp(before, a.str("app"), a.int("page"))) {
                is HomeResult.Placed -> r.home
                is HomeResult.AlreadyThere -> before.also { outcome = "already" }
                HomeResult.NoRoom -> before.also { outcome = "noRoom" }
            }
            "addWidget" -> {
                val widget = PlacedWidget(
                    appWidgetId = a.int("id"),
                    provider = "provider/${a.int("id")}",
                    spanX = a.int("spanX"),
                    spanY = a.int("spanY"),
                )
                when (val r = HomeGrid.addingWidget(before, widget, a.int("page"))) {
                    is HomeResult.Placed -> r.home
                    is HomeResult.AlreadyThere -> before.also { outcome = "already" }
                    HomeResult.NoRoom -> before.also { outcome = "noRoom" }
                }
            }
            "move" -> {
                val key = itemKey(before, a.int("item")) ?: return skipped()
                HomeGrid.moving(before, key, a.int("page"), a.int("x"), a.int("y"))
            }
            "drop" -> {
                val tiles = before.tiles.orEmpty()
                val dragged = tiles.getOrNull(a.int("dragged"))?.takeIf { it.kind == TileKind.App }
                    ?: return skipped()
                val target = tiles.getOrNull(a.int("target"))?.let(::tileKey) ?: return skipped()
                HomeGrid.droppingOnTile(before, HomeItemKey.App(dragged.appId!!), target)
            }
            "remove" -> {
                val key = itemKey(before, a.int("item")) ?: return skipped()
                removed += membersOf(before, key)
                HomeGrid.removing(before, key)
            }
            "removeFromFolder" -> {
                val folder = before.tiles.orEmpty().filter { it.kind == TileKind.Folder }
                    .getOrNull(a.int("folder"))?.folder ?: return skipped()
                val app = folder.appIds.getOrNull(a.int("member")) ?: return skipped()
                removed += app
                HomeGrid.removingFromFolder(before, folder.id, app)
            }
            "resize" -> {
                val widget = before.widgets.getOrNull(a.int("widget")) ?: return skipped()
                HomeGrid.resizingWidget(before, widget.appWidgetId, a.int("spanX"), a.int("spanY"))
            }
            "resizeFolder" -> {
                val folder = folderAt(before, a.int("folder")) ?: return skipped()
                // The frame shows where the folder would go, so what it shows must happen.
                val shown = HomeGrid.folderRect(before, folder.id, a.int("span"))
                val now = before.tiles.orEmpty().single { it.folder?.id == folder.id }.rect
                offered = shown != null && shown != now
                HomeGrid.resizingFolder(before, folder.id, a.int("span"))
            }
            "grid" -> when (val r = HomeGrid.withGrid(before, a.int("columns"), a.int("rows"))) {
                is HomeResult.Placed -> r.home
                else -> before.also { outcome = "noRoom" }
            }
            // A folder member dragged out onto a cell or dock slot, as HomeScreen drops it.
            "folderOut" -> {
                val folder = folderAt(before, a.int("folder")) ?: return skipped()
                val app = folder.appIds.getOrNull(a.int("member")) ?: return skipped()
                val page = a.int("page")
                val target = if (page == HomeTile.DOCK_PAGE) DropTarget.Dock(a.int("x")) else DropTarget.Cell(page, a.int("x"), a.int("y"))
                val targetKey = (target as? DropTarget.Cell)?.let { tileKeyAt(before, it.page, it.x, it.y) }
                // An empty, in-bounds page cell has room, so the drop must be taken.
                offered = target is DropTarget.Cell && isEmptyCell(before, target.page, target.x, target.y)
                dropFromFolder(before, folder.id, app, target, targetKey)
            }
            // The accessibility "Move to dock" / "Move to page" actions on a tile, offered only
            // when HomeTileMoves finds a spot, exactly as HomeScreen.actionsForTile decides.
            "tileToDock", "tileToPage" -> {
                val tile = before.tiles.orEmpty().getOrNull(a.int("tile")) ?: return skipped()
                val key = tileKey(tile) ?: return skipped()
                if (op == "tileToDock") {
                    if (tile.page == HomeTile.DOCK_PAGE) return skipped()
                    val slot = HomeTileMoves.firstFreeDockSlot(before, key) ?: return skipped()
                    offered = true
                    HomeGrid.moving(before, key, HomeTile.DOCK_PAGE, slot, 0)
                } else {
                    if (tile.page != HomeTile.DOCK_PAGE) return skipped()
                    val spot = HomeTileMoves.firstFreePageSpot(before, key) ?: return skipped()
                    offered = true
                    HomeGrid.moving(before, key, spot.page, spot.rect.x, spot.rect.y)
                }
            }
            // The same actions on a folder member, as actionsForFolderMember runs them.
            "memberToDock", "memberToPage" -> {
                val folder = folderAt(before, a.int("folder")) ?: return skipped()
                val app = folder.appIds.getOrNull(a.int("member")) ?: return skipped()
                val key = HomeItemKey.App(app)
                if (op == "memberToDock") {
                    val slot = HomeTileMoves.firstFreeDockSlot(before, key) ?: return skipped()
                    offered = true
                    dropFromFolder(before, folder.id, app, DropTarget.Dock(slot), targetTileKey = null)
                } else {
                    val spot = HomeTileMoves.firstFreePageSpot(before, key) ?: return skipped()
                    offered = true
                    dropFromFolder(before, folder.id, app, DropTarget.Cell(spot.page, spot.rect.x, spot.rect.y), targetTileKey = null)
                }
            }
            "addPage" -> HomeGrid.addingPage(before)
            "removePage" -> HomeGrid.removingEmptyPage(before, a.int("page"))
            "addClock" -> when (val r = HomeGrid.addingBuiltin(before, BuiltinWidgetKind.Clock, a.int("page"))) {
                is HomeResult.Placed -> r.home
                is HomeResult.AlreadyThere -> before.also { outcome = "already" }
                HomeResult.NoRoom -> before.also { outcome = "noRoom" }
            }
            "toggleMedia" -> before.copy(showMedia = !before.showMedia)
            else -> throw HostError.defect("unknown op $op")
        }
        home = written.normalized(emptyList())
        lastOutcome = "$op:${if (written == before) "unchanged" else outcome}"
        if (written == before && outcome == "changed") outcome = "unchanged"
        // The media card's switch takes or frees its row and relies on the read to re-lay page 0; every
        // grid edit must write a home the read leaves alone, or the UI shows items jump after it.
        val readMoved = op != "toggleMedia" && home != written

        val lostApps = (appsOn(before) - appsOn(home) - removed).sorted()
        val lostWidgets = (widgetIds(before) - widgetIds(home) - removed.mapNotNull { it.removePrefix("widget:").toIntOrNull() }.toSet()).sorted()
        return jsonObj(
            "outcome" to jsonStr(outcome),
            "lostApps" to jsonArr(lostApps.map(::jsonStr)),
            "lostWidgets" to jsonArr(lostWidgets.map(::jsonInt)),
            "readMoved" to jsonBool(readMoved),
            "offeredButUnchanged" to jsonBool(offered && written == before),
            "before" to jsonStr(if (offered && written == before) before.describe() else ""),
            "written" to jsonStr(if (readMoved) written.describe() else ""),
            "read" to jsonStr(if (readMoved) home.describe() else ""),
        )
    }

    override fun observe(): JsonValue = jsonObj(
        "pages" to jsonInt(home.pageCount),
        "tiles" to jsonInt(home.tiles.orEmpty().size),
        "widgets" to jsonInt(home.widgets.size),
    )

    private fun skipped(): JsonValue = jsonObj(
        "outcome" to jsonStr("skipped").also { lastOutcome = "skipped" },
        "lostApps" to jsonArr(),
        "lostWidgets" to jsonArr(),
        "readMoved" to jsonBool(false),
    )
}

/** A short, id-free picture of the layout for failure messages. */
internal fun HomeSettings.describe(): String = buildString {
    append("${layout.columns}x${layout.rows} pages=$pageCount media=${if (showMedia) "row$mediaRow" else "off"} |")
    tiles.orEmpty().forEach { tile ->
        val name = if (tile.kind == TileKind.App) tile.appId else "folder${tile.folder?.appIds}"
        append(" $name@${tile.page}:(${tile.x},${tile.y})")
        if (tile.isLargeFolder) append("${tile.spanX}x${tile.spanY}")
    }
    widgets.forEach { w -> append(" w${w.appWidgetId}@${w.page}:(${w.x},${w.y})${w.spanX}x${w.spanY}") }
}

private fun folderAt(home: HomeSettings, index: Int) =
    home.tiles.orEmpty().filter { it.kind == TileKind.Folder }.getOrNull(index)?.folder

/** A page cell inside the grid (outside the media card's row) that no tile or widget covers. */
private fun isEmptyCell(home: HomeSettings, page: Int, x: Int, y: Int): Boolean {
    val spec = GridSpec.of(home)
    if (page !in 0 until home.pageCount || x !in 0 until spec.columns || y !in 0 until spec.rows || !spec.takesRows(page, y)) return false
    val tileThere = tileKeyAt(home, page, x, y) != null
    val widgetThere = home.widgets.any { w -> w.page == page && x in w.x until w.x + w.spanX && y in w.y until w.y + w.spanY }
    return !tileThere && !widgetThere
}

/** The tile over that cell, if any, as DragRules looks it up: a large folder covers four. */
private fun tileKeyAt(home: HomeSettings, page: Int, x: Int, y: Int): HomeItemKey? =
    home.tiles.orEmpty().firstOrNull { it.page == page && it.rect.overlaps(CellRect(x, y)) }?.let(::tileKey)

/** Every item on Home in a stable order: tiles first, then widgets. */
internal fun itemKey(home: HomeSettings, index: Int): HomeItemKey? {
    val tiles = home.tiles.orEmpty().mapNotNull(::tileKey)
    val widgets = home.widgets.map { HomeItemKey.Widget(it.appWidgetId) }
    return (tiles + widgets).getOrNull(index)
}

internal fun tileKey(tile: HomeTile): HomeItemKey? = when (tile.kind) {
    TileKind.App -> tile.appId?.let { HomeItemKey.App(it) }
    TileKind.Folder -> tile.folder?.let { HomeItemKey.Folder(it.id) }
}

private fun membersOf(home: HomeSettings, key: HomeItemKey): Set<String> = when (key) {
    is HomeItemKey.App -> setOf(key.appId)
    is HomeItemKey.Folder -> home.tiles.orEmpty().firstOrNull { it.folder?.id == key.folderId }?.folder?.appIds.orEmpty().toSet()
    is HomeItemKey.Widget -> setOf("widget:${key.appWidgetId}")
}

internal fun appsOn(home: HomeSettings): Set<String> = home.tiles.orEmpty().flatMap { tile ->
    when (tile.kind) {
        TileKind.App -> listOfNotNull(tile.appId)
        TileKind.Folder -> tile.folder?.appIds.orEmpty()
    }
}.toSet()

private fun widgetIds(home: HomeSettings): Set<Int> = home.widgets.map { it.appWidgetId }.toSet()

private fun JsonObject.str(key: String): String = this[key]?.asString ?: throw HostError.defect("no $key")

private fun JsonObject.int(key: String): Int = this[key]?.asInt ?: throw HostError.defect("no $key")
