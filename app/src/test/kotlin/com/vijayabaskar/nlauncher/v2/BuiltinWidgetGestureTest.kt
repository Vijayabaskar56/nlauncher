package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A built-in widget through Home's own gestures: its long-press menu, the resize frame, which
 * stops at the kind's minimum, and remove with Undo. The grid rules have their own JVM tests.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class BuiltinWidgetGestureTest {
    @get:Rule
    val rule = createComposeRule()

    private var latest: HomeSettings? = null

    /** Music across the two free rows of page 0, under the clock, media and app rows. */
    private val music = PlacedWidget(
        appWidgetId = -1,
        provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Music),
        page = 0,
        x = 0,
        y = 3,
        spanX = 4,
        spanY = 2,
    )

    private fun showHome(widget: PlacedWidget = music) {
        rule.setContent {
            V2Screenshot.Frame(V2Screenshot.SCREEN_WIDTH_DP, V2Screenshot.SCREEN_HEIGHT_DP, wallpaper = false) {
                ProductionEditableHomeFixture(extraWidgets = listOf(widget)) { home -> latest = home }
            }
        }
        rule.waitForIdle()
    }

    private fun placedMusic(): PlacedWidget? = latest?.widgets?.firstOrNull { widget -> widget.builtinKind == BuiltinWidgetKind.Music }

    @Test
    fun aLongPressOpensTheMenuNamedForTheWidget() {
        showHome()
        rule.onNodeWithContentDescription("Music").performTouchInput { longClick() }
        rule.waitForIdle()
        assertNotNull(rule.onNodeWithText("Resize").fetchSemanticsNode())
        assertNotNull(rule.onNodeWithText("Widget settings").fetchSemanticsNode())
        assertNotNull(rule.onNodeWithText("Remove").fetchSemanticsNode())
    }

    @Test
    fun theWidgetSettingsSheetStoresTheShapeAndFace() {
        showHome(music.copy(spanX = 2, spanY = 2))
        rule.onNodeWithContentDescription("Music").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("Widget settings").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Circle").performClick()
        rule.waitForIdle()
        assertEquals(WidgetShape.Circle, placedMusic()!!.shape)
        rule.onNodeWithText("Album art").performClick()
        rule.waitForIdle()
        assertEquals(WidgetFace.MusicArtwork, placedMusic()!!.face)
    }

    @Test
    fun resizingStopsAtTheKindsMinimum() {
        showHome()
        val bounds = rule.onNodeWithContentDescription("Music").getUnclippedBoundsInRoot()
        rule.onNodeWithContentDescription("Music").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("Resize").performClick()
        rule.waitForIdle()

        // Drag the right-edge handle all the way left: far past one column.
        val handle = Offset(bounds.right.value, ((bounds.top + bounds.bottom) / 2).value)
        rule.onRoot().performTouchInput {
            down(handle)
            repeat(20) { step -> moveTo(handle - Offset(15f * (step + 1), 0f)) }
            up()
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()

        val resized = placedMusic()
        assertNotNull("the resize wrote nothing", resized)
        assertEquals(2, resized!!.spanX)
        assertEquals(2, resized.spanY)
    }

    @Test
    fun removingFromTheMenuThenUndoBringsItBack() {
        showHome()
        rule.onNodeWithContentDescription("Music").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("Remove").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertTrue("Music is still placed", placedMusic() == null && latest != null)

        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()
        assertEquals(music, placedMusic())
    }
}
