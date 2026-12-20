package com.vijayabaskar.nlauncher.settings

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
}
