package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2EditBarAction
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
// Legacy Robolectric graphics measures text as almost no width; label fit needs real metrics.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeChromeLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun pageDotsSitInTheMiddleOfTheScreen() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                HomeScreen(
                    home = HomeSettings(
                        showClock = false,
                        showMedia = false,
                        pageCount = 3,
                        layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = false),
                        tiles = emptyList(),
                        widgets = emptyList(),
                    ),
                    apps = emptyMap(),
                    hiddenApps = emptySet(),
                    icons = HomeIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                    iconStyleKey = 0,
                    badgeCount = { 0 },
                    initialPage = 0,
                    resets = 0,
                    resetToFirstPage = false,
                    openFolderId = null,
                    gestureActions = emptyMap(),
                    onGesture = { _, _ -> },
                    onPageSettled = {},
                    onOpenFolder = {},
                    onLaunch = { _, _ -> },
                    onOpenSearch = {},
                    onHomeChange = {},
                    onAppInfo = {},
                    onUninstall = {},
                    loadSystemFlags = { null },
                    onAddWidget = {},
                    onOpenSettings = {},
                    onDeleteWidget = {},
                )
            }
        }
        val dots = rule.onNodeWithTag("home_page_dots", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val center = (dots.left.value + dots.right.value) / 2f
        assertEquals(412f / 2f, center, 1f)
    }

    private fun showDock(widthDp: Int) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                HomeEditDock(
                    actions = listOf(
                        V2EditBarAction("Widgets", V2Glyphs.Grid),
                        V2EditBarAction("Wallpaper", V2Glyphs.Gallery),
                        V2EditBarAction("Settings", V2Glyphs.Settings),
                    ),
                    onAction = {},
                    onDone = {},
                    doneLabel = "Done",
                    modifier = Modifier
                        .width(widthDp.dp)
                        .padding(horizontal = HomeMetrics.padH)
                        .fillMaxWidth(),
                )
            }
        }
    }

    private fun assertWhole(text: String) {
        val node = rule.onNodeWithText(text, useUnmergedTree = true)
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        // With softWrap off the paragraph spans the whole constraint, so check the drawn line.
        assertFalse("$text is ellipsized", layout.isLineEllipsized(0))
        val lineWidth = layout.getLineRight(0) - layout.getLineLeft(0)
        assertTrue("$text is wider than its box: $lineWidth > ${layout.size.width}", lineWidth <= layout.size.width + 0.5f)
        val box = node.getUnclippedBoundsInRoot()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        assertTrue("$text runs off the screen", box.left >= root.left && box.right <= root.right)
    }

    @Test
    fun editDockShowsEveryLabelAndDoneWhole() {
        showDock(412)
        listOf("Widgets", "Wallpaper", "Settings", "Done").forEach(::assertWhole)
    }

    @Test
    fun editDockFitsACompactScreen() {
        showDock(360)
        listOf("Widgets", "Wallpaper", "Settings", "Done").forEach(::assertWhole)
    }
}
