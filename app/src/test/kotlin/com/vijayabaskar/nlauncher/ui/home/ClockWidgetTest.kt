package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.homegrid.normalized
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The clock on Home answers a hold, Remove, Undo and a double tap as a widget on the wallpaper should. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ClockWidgetTest {
    @get:Rule
    val rule = createComposeRule()

    private var home by mutableStateOf(
        HomeSettings(
            showMedia = false,
            pageCount = 1,
            layout = HomeLayout(columns = 4, rows = 5, iconScalePercent = 100, showLabels = false),
            tiles = emptyList(),
        ).normalized(emptyList()),
    )
    private val gestures = mutableListOf<HomeGesture>()
    private val deleted = mutableListOf<Int>()

    /** The clock speaks the time and the date as one phrase, so its colon finds it. */
    private val clock = hasContentDescription(":", substring = true)

    private fun show() = rule.setContent {
        NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
            HomeScreen(
                home = home,
                apps = emptyMap(),
                hiddenApps = emptySet(),
                icons = HomeIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                iconStyleKey = 0,
                badgeCount = { 0 },
                initialPage = 0,
                resets = 0,
                resetToFirstPage = false,
                openFolderId = null,
                gestureActions = mapOf(HomeGesture.DoubleTap to GestureAction.LockScreen),
                onGesture = { gesture, _ -> gestures += gesture },
                onPageSettled = {},
                onOpenFolder = {},
                onLaunch = { _, _ -> },
                onOpenSearch = {},
                onHomeChange = { transform -> home = transform(home) },
                onAppInfo = {},
                onUninstall = {},
                onAddWidget = {},
                onOpenSettings = {},
                onDeleteWidget = { id -> deleted += id },
            )
        }
    }

    @Test
    fun `holding the clock offers Resize and Remove, and Undo brings a removed clock back`() {
        show()
        val before = home.widgets.single()
        assertEquals(BuiltinWidgetKind.Clock, before.builtinKind)

        rule.onNode(clock).performTouchInput { longClick() }
        rule.onNodeWithText("Resize").assertIsDisplayed()
        rule.onNodeWithText("Remove").performClick()
        rule.waitForIdle()
        rule.onNode(clock).assertDoesNotExist()
        assertTrue(home.widgets.isEmpty())

        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()
        rule.onNode(clock).assertIsDisplayed()
        assertEquals(before, home.widgets.single())
    }

    @Test
    fun `a double tap on the clock still counts as one on the wallpaper`() {
        show()
        rule.onNode(clock).performTouchInput { doubleClick() }
        rule.waitForIdle()
        assertEquals(listOf(HomeGesture.DoubleTap), gestures)
    }

    @Test
    fun `tapping the clock cycles its face after the double tap window`() {
        show()
        val before = home.widgets.single().face
        assertEquals(com.vijayabaskar.nlauncher.settings.WidgetFace.Auto, before)
        rule.onNode(clock).performTouchInput { click() }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(com.vijayabaskar.nlauncher.settings.WidgetFace.ClockDotAnalog, home.widgets.single().face)
    }

    @Test
    fun `the clock's time description and face change are one node`() {
        show()
        val node = rule.onNode(clock).fetchSemanticsNode()
        val click = node.config.getOrNull(SemanticsActions.OnClick)
        assertNotNull("the node that names the time has the click action", click)
        assertEquals("Change clock face", click!!.label)
    }
}
