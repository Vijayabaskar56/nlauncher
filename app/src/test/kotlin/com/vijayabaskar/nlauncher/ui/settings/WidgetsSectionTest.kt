package com.vijayabaskar.nlauncher.ui.settings

import android.app.Application
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.home.AllFilesAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WidgetsSectionTest {
    @get:Rule
    val rule = createComposeRule()

    private val music = builtin(-1, BuiltinWidgetKind.Music, page = 0, y = 2, spanY = 1)
    private val calendar = builtin(-2, BuiltinWidgetKind.Calendar, page = 0, y = 3, spanY = 2)
    private val home = mutableStateOf(HomeSettings(showClock = false, tiles = emptyList(), pageCount = 2, widgets = listOf(music, calendar)))
    private val messages = SettingsMessages()

    /** While true a change waits in [unstored], as it does while the settings file is written. */
    private var storeIsSlow = false
    private val unstored = mutableListOf<(HomeSettings) -> HomeSettings>()

    private val clock = PlacedWidget(appWidgetId = 7, provider = "com.a/.Clock", page = 0, x = 0, y = 2, spanX = 2, spanY = 1)

    private fun undo() {
        rule.runOnUiThread { messages.act() }
        rule.waitForIdle()
    }

    private fun builtin(id: Int, kind: BuiltinWidgetKind, page: Int, y: Int, spanY: Int) = PlacedWidget(
        appWidgetId = id,
        provider = PlacedWidget.builtinProvider(kind),
        page = page,
        x = 0,
        y = y,
        spanX = 4,
        spanY = spanY,
    )

    private fun setSection(start: HomeSettings = home.value) {
        home.value = start
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                CompositionLocalProvider(LocalSettingsMessages provides messages) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        WidgetsSection(
                            home = home.value,
                            onHomeChange = { transform -> if (storeIsSlow) unstored += transform else home.value = transform(home.value) },
                            showTitle = false,
                        )
                    }
                }
            }
        }
    }

    /** Whether anything is drawn: a row left at alpha 0 keeps its semantics, so only its pixels tell. */
    private fun SemanticsNodeInteraction.isDrawn(): Boolean {
        val bitmap = captureToImage().asAndroidBitmap()
        val colours = HashSet<Int>()
        for (x in 0 until bitmap.width) for (y in 0 until bitmap.height) colours += bitmap.getPixel(x, y)
        return colours.size > 1
    }

    private fun moveMusicToPageTwo(isOpen: Boolean = false) {
        if (!isOpen) rule.onNodeWithContentDescription("Move Music to another page").performClick()
        rule.onNode(hasText("Page 2") and hasClickAction()).performClick()
        rule.waitForIdle()
    }

    @Test
    fun theWidgetAfterARemovedOneStaysVisible() {
        setSection()

        rule.onNodeWithContentDescription("Remove Music").performClick()
        rule.waitForIdle()

        assertEquals(listOf(calendar), home.value.widgets)
        assertTrue("the Calendar row is drawn", rule.onNodeWithText("Calendar").isDrawn())
    }

    @Test
    fun thePageAfterAnEmptiedOneStaysVisible() {
        setSection(HomeSettings(showClock = false, tiles = emptyList(), pageCount = 2, widgets = listOf(music, calendar.copy(page = 1, y = 0))))

        rule.onNodeWithContentDescription("Remove Music").performClick()
        rule.waitForIdle()

        assertTrue("the Calendar row is drawn", rule.onNodeWithText("Calendar").isDrawn())
    }

    @Test
    fun aFullPageSaysSoAndCannotBePicked() {
        val filler = builtin(-3, BuiltinWidgetKind.Notes, page = 1, y = 0, spanY = 5)
        val start = HomeSettings(showClock = false, tiles = emptyList(), pageCount = 2, widgets = listOf(music, filler))
        setSection(start)

        rule.onNodeWithContentDescription("Move Music to another page").performClick()
        rule.onNode(hasText("Page 2") and hasText("No room on this page")).assertIsNotEnabled()
        moveMusicToPageTwo(isOpen = true)

        assertEquals(start, home.value)
    }

    @Test
    fun aRemovedBuiltInWidgetComesBackWhereItWas() {
        setSection()
        rule.onNodeWithContentDescription("Remove Music").performClick()
        rule.waitForIdle()

        assertEquals("Removed Music", messages.current?.text)
        undo()

        assertEquals(setOf(music, calendar), home.value.widgets.toSet())
        assertTrue("the Music row is drawn", rule.onNodeWithText("Music").isDrawn())
    }

    @Test
    fun aRemovedAppWidgetComesBackWithItsId() {
        setSection(HomeSettings(showClock = false, tiles = emptyList(), pageCount = 1, widgets = listOf(clock)))

        rule.onNodeWithContentDescription("Remove Widget no longer available").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("No widgets on the home pages yet").assertExists()
        undo()
        assertEquals(listOf(clock), home.value.widgets)
    }

    @Test
    fun anUndoWithNoRoomLeftSaysSo() {
        setSection(HomeSettings(showClock = false, tiles = emptyList(), pageCount = HomeSettings.MAX_PAGES, widgets = listOf(clock)))
        rule.onNodeWithContentDescription("Remove Widget no longer available").performClick()
        rule.waitForIdle()

        val full = (0 until HomeSettings.MAX_PAGES).map { page ->
            clock.copy(appWidgetId = 100 + page, page = page, x = 0, y = 0, spanX = home.value.layout.columns, spanY = home.value.layout.rows)
        }
        rule.runOnUiThread { home.value = home.value.copy(widgets = full) }
        rule.waitForIdle()
        undo()

        assertEquals(full, home.value.widgets)
        assertEquals("No room on Home", messages.current?.text)
    }

    @Test
    fun aSecondTapOnRemoveLeavesTheFirstUndoAlone() {
        setSection()
        storeIsSlow = true
        rule.onNodeWithContentDescription("Remove Music").performClick()
        val first = messages.current
        rule.onNodeWithContentDescription("Remove Music").performClick()
        assertSame("the first message would free the widget as it goes", first, messages.current)
        assertEquals(1, unstored.size)

        undo()
        storeIsSlow = false
        rule.runOnUiThread { unstored.forEach { change -> home.value = change(home.value) } }
        rule.waitForIdle()
        assertEquals(setOf(music, calendar), home.value.widgets.toSet())
        rule.onNodeWithContentDescription("Remove Music").performClick()
        rule.waitForIdle()
        assertEquals("and it can be removed again", listOf(calendar), home.value.widgets)
    }

    @Test
    fun aRemovedWidgetsRowKeepsItsNameWhileItCloses() {
        setSection()
        rule.mainClock.autoAdvance = false

        rule.onNodeWithContentDescription("Remove Music").performClick()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }

        // A row on its way out is no stop for a screen reader any more.
        rule.onNodeWithText("Music", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Widget no longer available", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun choosingThePageAWidgetIsOnChangesNothing() {
        setSection()

        rule.onNodeWithContentDescription("Move Music to another page").performClick()
        rule.onNode(hasText("Page 1") and hasClickAction()).performClick()
        rule.waitForIdle()

        assertEquals(null, messages.current)
        assertTrue("the Music row is drawn", rule.onNodeWithText("Music").isDrawn())
    }

    @Test
    fun movingToAPageWithRoomMovesTheWidget() {
        setSection()

        moveMusicToPageTwo()

        assertEquals(1, home.value.widgets.single { widget -> widget.appWidgetId == music.appWidgetId }.page)
        assertTrue("the Music row is drawn", rule.onNodeWithText("Music").isDrawn())
    }

    @Test
    fun thePickerOpensOverTheWholePageInItsOwnWindow() {
        setSection()

        rule.onNodeWithText("Add widget").performClick()
        rule.waitForIdle()

        rule.onNode(isDialog()).assertExists()
    }

    @Test
    fun glassWithoutWallpaperAccessOffersIt() {
        setSection()
        rule.onNodeWithText("Wallpaper access").assertDoesNotExist()

        rule.onNodeWithText("Glass widgets").performScrollTo().performClick()

        assertTrue(home.value.glassWidgets)
        rule.onNodeWithContentDescription("Allow, Wallpaper access").performScrollTo().performClick()
        val opened = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, opened.action)
    }

    @Test
    @Config(shadows = [AllFilesAccess::class])
    fun glassWithWallpaperAccessOffersNothingMore() {
        setSection(home.value.copy(glassWidgets = true))

        rule.onNodeWithText("Wallpaper access").assertDoesNotExist()
    }
}
