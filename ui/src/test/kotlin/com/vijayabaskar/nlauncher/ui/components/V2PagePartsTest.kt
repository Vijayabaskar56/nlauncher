package com.vijayabaskar.nlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Page and sheet titles and headers, fields and the empty message. 1 dp is 1 px here. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2PagePartsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun setContent(content: @Composable () -> Unit) = rule.setContent {
        NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Page) {
            Box(Modifier.background(Color.Black)) { content() }
        }
    }

    /** How far across the title its full ink reaches, 0f to 1f. Dots that are off are far dimmer. */
    private fun litShare(): Float {
        val area = rule.onNodeWithText("HHHHHHHH").fetchSemanticsNode().boundsInWindow
        val shot = rule.runOnUiThread {
            val view = rule.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val lastLit = (area.left.toInt() until area.right.toInt()).lastOrNull { x ->
            (area.top.toInt() until area.bottom.toInt()).any { y -> android.graphics.Color.red(shot.getPixel(x, y)) > 150 }
        } ?: return 0f
        return (lastLit + 1 - area.left) / area.width
    }

    @Test
    fun aTitleIsWholeOnItsFirstFrame() {
        rule.mainClock.autoAdvance = false
        setContent { V2PageTitle("HHHHHHHH") }
        rule.mainClock.advanceTimeByFrame()
        assertTrue(litShare() > 0.95f)
        rule.onNodeWithText("HHHHHHHH").assert(isHeading())
    }

    @Test
    fun aPageHeaderLeavesTwentyFourUnderItsTitle() {
        var backs = 0
        setContent { V2PageHeader("Tags", onBack = { backs++ }, modifier = Modifier.testTag("header")) }
        val header = rule.onNodeWithTag("header").fetchSemanticsNode().boundsInWindow
        val title = rule.onNodeWithText("Tags").fetchSemanticsNode().boundsInWindow
        assertEquals(24f, header.bottom - title.bottom, 0.5f)
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun aSheetHeaderIsAHeadingThatItsActionNeverMoves() {
        val hasAction = mutableStateOf(false)
        setContent {
            V2SheetHeader(
                title = "Pick an app",
                action = { if (hasAction.value) V2ActionButton("Reset", onClick = {}, compact = true) },
            )
        }
        val title = rule.onNodeWithText("Pick an app")
        title.assert(isHeading())
        val alone = title.fetchSemanticsNode().boundsInWindow
        hasAction.value = true
        rule.onNodeWithText("Reset").assertExists()
        assertEquals(alone, title.fetchSemanticsNode().boundsInWindow)
    }

    @Test
    fun aMessageShowsItsButtonOnlyWithSomethingToDo() {
        var clears = 0
        setContent {
            Column {
                V2Message("Nothing hidden")
                V2Message("No match", actionLabel = "Clear", onAction = { clears++ })
                V2Message("No button", actionLabel = "Missing")
            }
        }
        rule.onNodeWithText("Clear").performClick()
        assertEquals(1, clears)
        rule.onNodeWithText("Missing").assertDoesNotExist()
    }

    @Test
    fun aFieldIsNamedByItsLabelOrElseItsPlaceholder() {
        setContent {
            Column {
                V2TextField("", {}, "Name", placeholder = "Work")
                V2TextField("", {}, placeholder = "Filter apps")
                V2TextField("", {}, placeholder = "example.com", spokenLabel = "Address", enabled = false)
            }
        }
        rule.onNodeWithContentDescription("Name").assertExists()
        rule.onNodeWithContentDescription("Filter apps").assertExists()
        rule.onNodeWithContentDescription("Address").assertIsNotEnabled()
    }

    @Test
    fun aFieldsErrorFadesOutBeforeItsSpaceCloses() {
        rule.mainClock.autoAdvance = false
        val error = mutableStateOf<String?>(null)
        setContent {
            V2TextField("Work", {}, "Name", Modifier.testTag("field"), supportingText = error.value, isError = error.value != null)
        }
        fun height() = rule.onNodeWithTag("field").fetchSemanticsNode().size.height
        fun show(message: String?) {
            error.value = message
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeByFrame()
        }
        rule.mainClock.advanceTimeByFrame()
        val rest = height()
        show("Enter a name")
        rule.mainClock.advanceTimeBy(400)
        val open = height()
        // Text rounds its line height to a whole pixel, which is a whole dp here.
        assertEquals("a line and its gap", rest + 25f, open.toFloat(), 1f)
        rule.onNodeWithContentDescription("Name")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Enter a name"))

        show(null)
        rule.mainClock.advanceTimeBy(32)
        val leaving = height()
        assertTrue("part way closed, was $leaving", leaving in rest + 1 until open)
        rule.onNodeWithText("Enter a name").assertExists()
        rule.mainClock.advanceTimeBy(300)
        assertEquals(rest, height())
        rule.onNodeWithText("Enter a name").assertDoesNotExist()
    }
}
