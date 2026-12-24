package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class QuickActionSettingsTest {
    private fun LauncherSettings.kinds() = effectiveQuickActions().map { entry -> entry.kind }

    @Test
    fun movingAKindUpSwapsItWithTheOneAbove() {
        val moved = LauncherSettings().withQuickActionMoved(QuickActionKind.Message, by = -1)

        assertEquals(listOf(QuickActionKind.OpenLink, QuickActionKind.Message, QuickActionKind.Call), moved.kinds().take(3))
        assertEquals("the whole order is stored once the user sets one", defaultQuickActionOrder.size, moved.quickActions.size)
    }

    @Test
    fun movingPastEitherEndChangesNothing() {
        val settings = LauncherSettings()

        assertEquals(settings.kinds(), settings.withQuickActionMoved(QuickActionKind.OpenLink, by = -1).kinds())
        assertEquals(settings.kinds(), settings.withQuickActionMoved(QuickActionKind.Share, by = 1).kinds())
    }

    @Test
    fun aKindThePageHidesKeepsItsPlaceAndIsSteppedOver() {
        val hidden = setOf(QuickActionKind.NewNote)
        val settings = LauncherSettings()

        val moved = settings.withQuickActionMoved(QuickActionKind.SearchWeb, by = -1, hidden).kinds()

        assertEquals(settings.kinds().indexOf(QuickActionKind.NewNote), moved.indexOf(QuickActionKind.NewNote))
        assertEquals(
            listOf(QuickActionKind.SearchWeb, QuickActionKind.NewNote, QuickActionKind.ScheduleEvent),
            moved.subList(moved.indexOf(QuickActionKind.SearchWeb), moved.indexOf(QuickActionKind.ScheduleEvent) + 1),
        )
    }

    @Test
    fun switchingAKindOffKeepsItsPlace() {
        val off = LauncherSettings().withQuickActionEnabled(QuickActionKind.Share, enabled = false)

        assertEquals(LauncherSettings().kinds(), off.kinds())
        assertFalse(off.effectiveQuickActions().first { entry -> entry.kind == QuickActionKind.Share }.enabled)
    }

    // Web engines.

    private val kagi = WebEngine(id = "a", name = "Kagi", urlTemplate = "https://kagi.com/search?q={terms}", prefix = "kg")
    private val mdn = WebEngine(id = "b", name = "MDN", urlTemplate = "https://developer.mozilla.org/search?q={terms}", prefix = "mdn")

    @Test
    fun savingANewEngineAddsItLast() {
        val settings = LauncherSettings(webEngines = listOf(kagi)).withWebEngineSaved(mdn)

        assertEquals(listOf(kagi, mdn), settings.webEngines)
    }

    @Test
    fun savingAnEngineWithAKnownIdReplacesItInPlace() {
        val renamed = kagi.copy(name = "Kagi search")
        val settings = LauncherSettings(webEngines = listOf(kagi, mdn)).withWebEngineSaved(renamed)

        assertEquals(listOf(renamed, mdn), settings.webEngines)
    }

    @Test
    fun deletingAnEngineDropsOnlyIt() {
        assertEquals(listOf(mdn), LauncherSettings(webEngines = listOf(kagi, mdn)).withoutWebEngine("a").webEngines)
    }

    @Test
    fun movingAnEngineSwapsItWithItsNeighbour() {
        val settings = LauncherSettings(webEngines = listOf(kagi, mdn))

        assertEquals(listOf(mdn, kagi), settings.withWebEngineMoved("b", by = -1).webEngines)
        assertEquals(listOf(kagi, mdn), settings.withWebEngineMoved("a", by = -1).webEngines)
    }

    // Apps to search in.

    @Test
    fun addingAnAppPutsItLastOnce() {
        val settings = LauncherSettings().withSearchAppAdded("com.a").withSearchAppAdded("com.b").withSearchAppAdded("com.a")

        assertEquals(listOf("com.a", "com.b"), settings.searchInApps)
    }

    @Test
    fun removingAnAppDropsOnlyIt() {
        val settings = LauncherSettings(searchInApps = listOf("com.a", "com.b")).withoutSearchApp("com.a")

        assertEquals(listOf("com.b"), settings.searchInApps)
    }

    @Test
    fun movingAnAppSwapsItWithItsNeighbour() {
        val settings = LauncherSettings(searchInApps = listOf("com.a", "com.b"))

        assertEquals(listOf("com.b", "com.a"), settings.withSearchAppMoved("com.b", by = -1).searchInApps)
        assertEquals(listOf("com.a", "com.b"), settings.withSearchAppMoved("com.b", by = 1).searchInApps)
    }

    // Custom actions.

    private val ddg = CustomIntentAction(id = "d", label = "DuckDuckGo", uriTemplate = "https://duckduckgo.com/?q={query}")
    private val maps = CustomIntentAction(id = "m", label = "Maps", uriTemplate = "geo:0,0?q={query}")

    @Test
    fun savingACustomActionAddsOrReplacesIt() {
        val renamed = ddg.copy(label = "Duck")
        val settings = LauncherSettings().withCustomActionSaved(ddg).withCustomActionSaved(maps).withCustomActionSaved(renamed)

        assertEquals(listOf(renamed, maps), settings.customIntentActions)
    }

    @Test
    fun deletingAndMovingCustomActions() {
        val settings = LauncherSettings(customIntentActions = listOf(ddg, maps))

        assertEquals(listOf(maps, ddg), settings.withCustomActionMoved("m", by = -1).customIntentActions)
        assertEquals(listOf(maps), settings.withoutCustomAction("d").customIntentActions)
    }
}
