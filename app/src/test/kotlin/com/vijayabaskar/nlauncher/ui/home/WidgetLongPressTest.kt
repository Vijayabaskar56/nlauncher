package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WidgetLongPressTest {
    @get:Rule
    val rule = createComposeRule()

    private val emptyIcons = HomeIcons(
        cached = { _, _ -> null },
        lastShown = { null },
        load = { _, _ -> null },
    )

    private fun home(): HomeSettings = HomeSettings(
        showClock = false,
        showMedia = false,
        pageCount = 1,
        layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = false),
        widgets = listOf(
            PlacedWidget(
                appWidgetId = 7,
                provider = "com.example.widget/.ClockWidget",
                heightDp = 176,
                page = 0,
                x = 0,
                y = 1,
                spanX = 2,
                spanY = 2,
            ),
        ),
        tiles = emptyList(),
    )

    private fun show(home: () -> HomeSettings, onChange: (HomeSettings) -> Unit) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                HomeScreen(
                    home = home(),
                    apps = emptyMap(),
                    hiddenApps = emptySet(),
                    icons = emptyIcons,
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
                    onHomeChange = { transform -> onChange(transform(home())) },
                    onAppInfo = {},
                    onUninstall = {},
                    loadSystemFlags = { null },
                    onAddWidget = {},
                    onOpenSettings = {},
                    onDeleteWidget = {},
                )
            }
        }
    }

    private fun longPressWidget() {
        rule.onNodeWithContentDescription("Widget").performTouchInput { longClick() }
        rule.waitForIdle()
    }

    @Test
    fun longPressShowsTheMenuBesideTheWidgetAndResizeOpensTheFrame() {
        show(::home, {})

        longPressWidget()

        rule.onNodeWithText("Resize").assertIsDisplayed()
        rule.onNodeWithText("Remove").assertIsDisplayed()
        val widget = rule.onNodeWithContentDescription("Widget").getUnclippedBoundsInRoot()
        val resize = rule.onNodeWithText("Resize").getUnclippedBoundsInRoot()
        assertTrue("The menu must not cover the widget", resize.bottom <= widget.top)

        rule.onNodeWithText("Resize").performClick()
        rule.onNodeWithText("Done").assertIsDisplayed()
    }

    @Test
    fun homePillKeepsOpenSearchAndHasTheMoreOptionsButton() {
        var overflowClicked = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) {
                    V2AskPill(
                        mode = V2AskPillMode.Resting,
                        placeholder = "Search",
                        onOverflowClick = { overflowClicked = true },
                        onOverflowAnchor = {},
                        onPillClick = {},
                        contentDescription = "Open search",
                    )
                }
            }
        }

        rule.onNodeWithContentDescription("Open search").assertIsDisplayed()
        rule.onNodeWithContentDescription("More options").performClick()
        assertTrue(overflowClicked)
    }

    @Test
    fun removeInTheWidgetMenuRemovesTheWidget() {
        var home by mutableStateOf(home())
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                HomeScreen(
                    home = home,
                    apps = emptyMap(),
                    hiddenApps = emptySet(),
                    icons = emptyIcons,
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
                    onHomeChange = { transform -> home = transform(home) },
                    onAppInfo = {},
                    onUninstall = {},
                    loadSystemFlags = { null },
                    onAddWidget = {},
                    onOpenSettings = {},
                    onDeleteWidget = {},
                )
            }
        }

        longPressWidget()
        rule.onNodeWithText("Remove").performClick()

        rule.onNodeWithContentDescription("Widget").assertDoesNotExist()
    }

    @Test
    fun undoBringsARemovedWidgetBackAndItsIdIsFreedOnlyAfterTheWindow() {
        var home by mutableStateOf(home())
        val deleted = mutableListOf<Int>()
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                HomeScreen(
                    home = home,
                    apps = emptyMap(),
                    hiddenApps = emptySet(),
                    icons = emptyIcons,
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
                    onHomeChange = { transform -> home = transform(home) },
                    onAppInfo = {},
                    onUninstall = {},
                    loadSystemFlags = { null },
                    onAddWidget = {},
                    onOpenSettings = {},
                    onDeleteWidget = { id -> deleted += id },
                )
            }
        }

        longPressWidget()
        rule.onNodeWithText("Remove").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Widget").assertDoesNotExist()
        assertTrue("the id must wait for the undo window", deleted.isEmpty())

        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Widget").assertIsDisplayed()
        assertEquals(7, home.widgets.single().appWidgetId)

        longPressWidget()
        rule.onNodeWithText("Remove").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(UndoWindowMs + 500)
        rule.waitForIdle()
        assertEquals(listOf(7), deleted)
        rule.onNodeWithText("Undo").assertDoesNotExist()
    }
}
