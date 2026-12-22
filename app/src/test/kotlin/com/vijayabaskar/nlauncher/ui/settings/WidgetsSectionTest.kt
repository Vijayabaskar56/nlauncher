package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
    private val home = mutableStateOf(HomeSettings(tiles = emptyList(), pageCount = 2, widgets = listOf(music, calendar)))
    private val messages = mutableListOf<Pair<String, (() -> Unit)?>>()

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
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WidgetsSection(
                        home = home.value,
                        onHomeChange = { transform -> home.value = transform(home.value) },
                        showTitle = false,
                        onMessage = { text, undo -> messages += text to undo },
                    )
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
        setSection(HomeSettings(tiles = emptyList(), pageCount = 2, widgets = listOf(music, calendar.copy(page = 1, y = 0))))

        rule.onNodeWithContentDescription("Remove Music").performClick()
        rule.waitForIdle()

        assertTrue("the Calendar row is drawn", rule.onNodeWithText("Calendar").isDrawn())
    }

    @Test
    fun aFullPageSaysSoAndCannotBePicked() {
        val filler = builtin(-3, BuiltinWidgetKind.Notes, page = 1, y = 0, spanY = 5)
        val start = HomeSettings(tiles = emptyList(), pageCount = 2, widgets = listOf(music, filler))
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

        val (text, undo) = messages.single()
        assertEquals("Removed Music", text)
        rule.runOnUiThread { undo!!() }
        rule.waitForIdle()

        assertEquals(setOf(music, calendar), home.value.widgets.toSet())
        assertTrue("the Music row is drawn", rule.onNodeWithText("Music").isDrawn())
    }

    @Test
    fun anAppWidgetIsRemovedWithNoUndoSinceItsIdIsFreed() {
        val clock = PlacedWidget(appWidgetId = 7, provider = "com.a/.Clock", page = 0, x = 0, y = 1, spanX = 2, spanY = 1)
        setSection(HomeSettings(tiles = emptyList(), pageCount = 1, widgets = listOf(clock)))

        rule.onNodeWithContentDescription("Remove Widget no longer available").performClick()
        rule.waitForIdle()

        assertEquals("Removed Widget no longer available" to null, messages.single())
        rule.onNodeWithText("No widgets on the home pages yet").assertExists()
    }

    @Test
    fun choosingThePageAWidgetIsOnChangesNothing() {
        setSection()

        rule.onNodeWithContentDescription("Move Music to another page").performClick()
        rule.onNode(hasText("Page 1") and hasClickAction()).performClick()
        rule.waitForIdle()

        assertEquals(emptyList<Any>(), messages)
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
}
