package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vijayabaskar.nlauncher.pinning.PinConfirmSheet
import com.vijayabaskar.nlauncher.pinning.PinKind
import com.vijayabaskar.nlauncher.pinning.PinOffer
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The widget picker and the pin sheet: both leave before what was picked lands on Home. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WidgetPickerSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private var isOpen by mutableStateOf(true)
    private val calls = mutableListOf<String>()

    private fun setPicker(pageCount: Int = 2, initialPage: Int = 0) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(), surface = V2Surface.Page) {
                if (isOpen) {
                    WidgetPickerSheet(
                        host = null,
                        pageCount = pageCount,
                        initialPage = initialPage,
                        columns = 4,
                        onPick = { _, _ -> },
                        onPickBuiltin = { kind: BuiltinWidgetKind, page -> calls += "${kind.token} on $page" },
                        onDismiss = {
                            calls += "dismissed"
                            isOpen = false
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun aPickClosesTheSheetAndThenAddsOnce() {
        setPicker()
        val music = rule.onNodeWithContentDescription("Music, ", substring = true)
        rule.mainClock.autoAdvance = false
        music.performClick()
        assertEquals("before another frame", listOf("dismissed", "music on 0"), calls)
        music.performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf("dismissed", "music on 0"), calls)
    }

    @Test
    fun theLastPagesChipStartsInView() {
        setPicker(pageCount = 8, initialPage = 7)
        rule.onNodeWithText("Page 8").assertIsDisplayed()
    }

    @Test
    fun addOnThePinSheetClosesItAndThenPins() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(), surface = V2Surface.Page) {
                if (isOpen) {
                    PinConfirmSheet(
                        offer = PinOffer(PinKind.Shortcut, label = "Navigate home", appLabel = "Atlas Maps", icon = null),
                        onAdd = { calls += "added" },
                        onDismiss = {
                            calls += "dismissed"
                            isOpen = false
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Add to Home").performClick()
        rule.waitForIdle()
        assertEquals(listOf("dismissed", "added"), calls)
    }
}
