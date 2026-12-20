package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.apps.shortcutTileId
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.SettingsJson
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PERSONAL_CHROME = "com.android.chrome/com.google.android.apps.chrome.Main@0"
private const val WORK_CHROME = "com.android.chrome/com.google.android.apps.chrome.Main@10"

/** The same package in two profiles, and pinned shortcuts, as Home tiles. */
class HomeGridProfilesTest {
    private val empty = HomeSettings(tiles = emptyList())

    @Test
    fun theSameAppInTwoProfiles_takesTwoTiles() {
        val withPersonal = (HomeGrid.addingApp(empty, PERSONAL_CHROME) as HomeResult.Placed).home
        val withBoth = HomeGrid.addingApp(withPersonal, WORK_CHROME)

        assertTrue(withBoth is HomeResult.Placed)
        val ids = (withBoth as HomeResult.Placed).home.tiles.orEmpty().map { tile -> tile.appId }
        assertEquals(listOf(PERSONAL_CHROME, WORK_CHROME), ids)
    }

    @Test
    fun theSameAppInTwoProfiles_hasTwoResultKeys() {
        assertTrue(ResultKey(ResultKind.App, PERSONAL_CHROME) != ResultKey(ResultKind.App, WORK_CHROME))
    }

    @Test
    fun aPinnedShortcutTile_survivesNormalizingAndARoundTrip() {
        val shortcut = shortcutTileId("com.example.maps", "home", 0)
        val placed = (HomeGrid.addingApp(empty, shortcut) as HomeResult.Placed).home

        val normalized = placed.normalized(favoriteApps = emptyList())
        val settings = SettingsJson.decode(
            SettingsJson.encode(com.vijayabaskar.nlauncher.settings.LauncherSettings(home = normalized)),
        )

        val tile = settings.home.tiles.orEmpty().single()
        assertEquals(TileKind.App, tile.kind)
        assertEquals(shortcut, tile.appId)
        assertTrue(HomeGrid.keepsEveryItem(placed, settings.home))
    }

    @Test
    fun aPinnedShortcut_neverJoinsOrFormsAFolder() {
        // A folder draws its members from the app list, so a shortcut inside one would vanish.
        val shortcut = shortcutTileId("com.example.maps", "home", 0)
        val withApp = (HomeGrid.addingApp(empty, PERSONAL_CHROME) as HomeResult.Placed).home
        val withBoth = (HomeGrid.addingApp(withApp, shortcut) as HomeResult.Placed).home

        assertEquals(withBoth, HomeGrid.droppingOnTile(withBoth, HomeItemKey.App(shortcut), HomeItemKey.App(PERSONAL_CHROME)))
        assertEquals(withBoth, HomeGrid.droppingOnTile(withBoth, HomeItemKey.App(PERSONAL_CHROME), HomeItemKey.App(shortcut)))

        val folder = HomeGrid.droppingOnTile(
            (HomeGrid.addingApp(withBoth, WORK_CHROME) as HomeResult.Placed).home,
            HomeItemKey.App(WORK_CHROME),
            HomeItemKey.App(PERSONAL_CHROME),
        )
        val folderId = folder.tiles.orEmpty().single { tile -> tile.kind == TileKind.Folder }.folder!!.id
        assertEquals(folder, HomeGrid.droppingOnTile(folder, HomeItemKey.App(shortcut), HomeItemKey.Folder(folderId)))
    }

    @Test
    fun aPinnedShortcutTile_isPlacedOnlyOnce() {
        val shortcut = shortcutTileId("com.example.maps", "home", 0)
        val placed = (HomeGrid.addingApp(empty, shortcut) as HomeResult.Placed).home

        assertTrue(HomeGrid.addingApp(placed, shortcut) is HomeResult.AlreadyThere)
    }
}
