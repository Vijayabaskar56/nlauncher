package com.vijayabaskar.nlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The title scan, page and sheet headers, fields and the empty message. 1 dp is 1 px here. */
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

    private fun afterTheDelay(ms: Int) = rule.mainClock.advanceTimeBy(V2Motion.titleScanDelayMs.toLong() + ms)

    @Test
    fun theTitleScansFromLeftToRightAtOneSpeed() {
        rule.mainClock.autoAdvance = false
        setContent { V2PageTitle("HHHHHHHH", scan = true) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("unlit while its page arrives", 0f, litShare(), 0f)
        afterTheDelay(V2Motion.titleScanMs / 2)
        assertEquals("half lit halfway through", 0.5f, litShare(), 0.15f)
        rule.mainClock.advanceTimeBy(V2Motion.titleScanMs.toLong())
        assertTrue("fully lit, was ${litShare()}", litShare() > 0.95f)
        rule.onNodeWithText("HHHHHHHH").assert(isHeading())
    }

    @Test
    fun aScanInterruptedByItsCallerFinishesFromWhereItIs() {
        rule.mainClock.autoAdvance = false
        val scan = mutableStateOf(true)
        setContent { V2PageTitle("HHHHHHHH", scan = scan.value) }
        afterTheDelay(V2Motion.titleScanMs / 2)
        val midway = litShare()
        // Back starts: the page leaving is no longer the one that arrived.
        scan.value = false
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        val after = litShare()
        assertTrue("carries on from $midway, was $after", after >= midway && after < midway + 0.3f)
        rule.mainClock.advanceTimeBy(V2Motion.titleScanMs.toLong())
        assertTrue(litShare() > 0.95f)
        scan.value = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeByFrame()
        assertTrue("a title in place does not scan again", litShare() > 0.95f)
    }

    @Test
    fun aTitleRestoredWithItsPageIsAlreadyLit() {
        rule.mainClock.autoAdvance = false
        val isPageShown = mutableStateOf(true)
        setContent {
            val pages = rememberSaveableStateHolder()
            if (isPageShown.value) pages.SaveableStateProvider("page") { V2PageTitle("HHHHHHHH", scan = true) }
        }
        afterTheDelay(V2Motion.titleScanMs * 2)
        for (shown in listOf(false, true)) {
            isPageShown.value = shown
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeByFrame()
        }
        assertTrue("lit from its first frame, was ${litShare()}", litShare() > 0.95f)
    }

    @Test
    fun aTitleIsLitAtOnceWithoutAnimationsAndByDefault() {
        val resolver = rule.activity.contentResolver
        Settings.Secure.putInt(resolver, "reduce_motion", 1)
        try {
            rule.mainClock.autoAdvance = false
            setContent { V2PageTitle("HHHHHHHH", scan = true) }
            rule.mainClock.advanceTimeByFrame()
            assertTrue(litShare() > 0.95f)
        } finally {
            Settings.Secure.putInt(resolver, "reduce_motion", 0)
        }
    }

    @Test
    fun aTitleDoesNotScanUnlessAsked() {
        rule.mainClock.autoAdvance = false
        setContent { V2PageTitle("HHHHHHHH") }
        rule.mainClock.advanceTimeByFrame()
        assertTrue(litShare() > 0.95f)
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
    fun aSheetHeaderIsAHeadingInsetByTheSheetsPadding() {
        setContent { V2SheetHeader("Pick an app", subtitle = "Swipe up") }
        rule.onNodeWithText("Pick an app").assert(isHeading())
        assertEquals(24f, rule.onNodeWithText("Pick an app").fetchSemanticsNode().boundsInWindow.left, 0.5f)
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
