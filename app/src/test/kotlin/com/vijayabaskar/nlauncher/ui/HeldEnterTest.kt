package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What `SearchTypingTest` cannot reach on screen: a keystroke not composed yet, Back, and empty results. */
class HeldEnterTest {
    private val chrome = SettingResult(
        SettingDestination(
            id = "setting:chrome",
            title = "Chrome",
            keywords = emptyList(),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.System,
        ),
    )
    private var now = 0L
    private val enter = HeldEnter { now }

    @Test
    fun aPressOverItsOwnResultsOpensAtOnce() {
        enter.show("c", chrome, isAnswered = true)
        assertEquals(chrome, enter.press(isKeyboardUp = true))
        assertFalse(enter.isHeld)
    }

    @Test
    fun aPressStraightAfterAKeystrokeDoesNotOpenTheOldTopHit() {
        enter.show("c", chrome, isAnswered = true)
        enter.typed("ca")
        assertNull("the row on screen is for c", enter.press(isKeyboardUp = true))
        // Search composes the new query over the old rows first.
        enter.show("ca", null, isAnswered = false)
        assertNull(enter.takeHeld(isKeyboardUp = true))
        assertTrue(enter.isHeld)
        enter.show("ca", chrome, isAnswered = true)
        assertEquals(chrome, enter.takeHeld(isKeyboardUp = true))
        assertNull("once", enter.takeHeld(isKeyboardUp = true))
    }

    @Test
    fun aPressRepeatedAsTheResultsArriveOpensOnce() {
        enter.show("c", null, isAnswered = false)
        enter.press(isKeyboardUp = true)
        enter.show("c", chrome, isAnswered = true)
        assertEquals(chrome, enter.takeHeld(isKeyboardUp = true))
        now += 200
        assertNull("the same request", enter.press(isKeyboardUp = true))
        now += 400
        assertEquals("a new one", chrome, enter.press(isKeyboardUp = true))
    }

    @Test
    fun aLetterTypedAndDeletedBeforeSearchComposesLeavesEnterWorking() {
        enter.show("c", chrome, isAnswered = true)
        enter.typed("ca")
        enter.typed("c")
        assertEquals(chrome, enter.press(isKeyboardUp = true))
    }

    @Test
    fun backLowersTheKeyboardAndDropsThePress() {
        enter.show("c", null, isAnswered = false)
        enter.press(isKeyboardUp = true)
        enter.show("c", chrome, isAnswered = true)
        assertNull(enter.takeHeld(isKeyboardUp = false))
        assertNull(enter.takeHeld(isKeyboardUp = true))
    }

    @Test
    fun aPressFromAHardwareKeyboardNeedsNoKeyboardOnScreen() {
        enter.show("c", null, isAnswered = false)
        enter.press(isKeyboardUp = false)
        enter.show("c", chrome, isAnswered = true)
        assertEquals(chrome, enter.takeHeld(isKeyboardUp = false))
    }

    @Test
    fun resultsWithNothingToOpenEndTheWait() {
        enter.show("zz", null, isAnswered = false)
        enter.press(isKeyboardUp = true)
        enter.show("zz", null, isAnswered = true)
        assertNull(enter.takeHeld(isKeyboardUp = true))
        enter.show("zz", chrome, isAnswered = true)
        assertNull("a card that lands late opens nothing", enter.takeHeld(isKeyboardUp = true))
    }
}
