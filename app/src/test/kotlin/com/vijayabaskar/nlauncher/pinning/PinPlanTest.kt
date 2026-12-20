package com.vijayabaskar.nlauncher.pinning

import com.vijayabaskar.nlauncher.apps.shortcutTileId
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val MAPS_HOME = shortcutTileId("com.example.maps", "home", 0)

class PinPlanTest {
    @Test
    fun aShortcut_isPlacedOnTheFirstFreeCellOfThePageShowing() {
        val home = HomeSettings(tiles = emptyList(), pageCount = 2)

        val plan = planShortcutPin(home, MAPS_HOME, preferredPage = 1)

        assertTrue(plan is ShortcutPinPlan.Place)
        val placed = (plan as ShortcutPinPlan.Place).home.tiles.orEmpty().single()
        assertEquals(TileKind.App, placed.kind)
        assertEquals(MAPS_HOME, placed.appId)
        assertEquals(1, placed.page)
    }

    @Test
    fun aShortcutAlreadyOnHome_isNotPlacedTwice() {
        val home = (HomeGrid.addingApp(HomeSettings(tiles = emptyList()), MAPS_HOME) as HomeResult.Placed).home

        assertEquals(ShortcutPinPlan.AlreadyThere, planShortcutPin(home, MAPS_HOME, preferredPage = 0))
    }

    @Test
    fun aFullHome_saysSoBeforeTheRequestIsAccepted() {
        assertEquals(ShortcutPinPlan.NoRoom, planShortcutPin(fullHome(), MAPS_HOME, preferredPage = 0))
    }

    @Test
    fun unreadSettings_placeNothing() {
        assertEquals(ShortcutPinPlan.NoRoom, planShortcutPin(home = null, tileId = MAPS_HOME, preferredPage = 0))
    }

    /** Every cell of every page taken by an app, so nothing more fits anywhere. */
    private fun fullHome(): HomeSettings {
        val layout = HomeLayout(columns = 3, rows = 4)
        val base = HomeSettings(layout = layout, pageCount = HomeSettings.MAX_PAGES, showClock = false, showMedia = false)
        val tiles = (0 until HomeSettings.MAX_PAGES).flatMap { page ->
            (0 until layout.rows).flatMap { y ->
                (0 until layout.columns).map { x ->
                    HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = "app$page.$x.$y/.Main@0")
                }
            }
        }
        return base.copy(tiles = tiles)
    }
}
