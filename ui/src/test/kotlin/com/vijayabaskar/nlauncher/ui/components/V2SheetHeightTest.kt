package com.vijayabaskar.nlauncher.ui.components

import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A sheet that opens partway: how it grows, settles and closes, and that its buttons stay in reach. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h1000dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Real text widths, which decide when buttons stack.
class V2SheetHeightTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var dismissed = 0
    private lateinit var list: LazyListState

    private fun setSheet(rows: Int = 60, opensPartway: Boolean = true) {
        rule.setContent {
            NLauncherTheme(ThemeSpec(), surface = V2Surface.Page) {
                list = rememberLazyListState()
                V2BottomSheet(onDismiss = { dismissed++ }, state = rememberV2SheetState(opensPartway)) {
                    V2SheetLayout(
                        title = "Pick",
                        modifier = Modifier.testTag("sheet"),
                        scroll = list,
                        buttons = { V2ActionButton("Done", onClick = {}) },
                    ) {
                        LazyColumn(state = list, modifier = Modifier.fillMaxWidth().testTag("list")) {
                            items(rows) { index -> Box(Modifier.fillMaxWidth().height(48.dp)) { Text("Row $index") } }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.bounds() = fetchSemanticsNode().boundsInWindow

    private val top: Float get() = rule.onNodeWithTag("sheet").bounds().top

    private fun drag(by: Float, millis: Long) {
        rule.onNodeWithTag("list").performTouchInput { dragFrom(if (by < 0) bottom - 20f else top + 20f, by, millis) }
        rule.waitForIdle()
    }

    private fun TouchInjectionScope.dragFrom(startY: Float, by: Float, millis: Long) =
        swipe(start = center.copy(y = startY), end = center.copy(y = startY + by), durationMillis = millis)

    @Test
    fun aLongListOpensPartwayWithItsButtonsInReach() {
        setSheet()
        assertTrue("opens over about 60% of the window, but its top was at $top", top in 390f..450f)
        assertTrue(rule.onNodeWithText("Done").bounds().bottom <= 1000f)
    }

    @Test
    fun aDragUpGrowsTheSheetBeforeTheListScrolls() {
        setSheet()
        val opened = top
        drag(by = -250f, millis = 900)
        assertTrue("grew", top < opened - 200f)
        assertEquals("the list only scrolls once the sheet is tall", 0, list.firstVisibleItemIndex)
        assertTrue(rule.onNodeWithText("Done").bounds().bottom <= 1000f)
    }

    @Test
    fun aShortSlowDragSettlesBack() {
        setSheet()
        val opened = top
        drag(by = -90f, millis = 900)
        assertEquals(opened, top, 1f)
        assertEquals(0, dismissed)
    }

    @Test
    fun aFlickDownClosesATallSheet() {
        setSheet()
        drag(by = -320f, millis = 900)
        drag(by = 250f, millis = 120)
        assertEquals(1, dismissed)
    }

    @Test
    fun aSlowDragDownReturnsATallSheetToItsOpeningHeight() {
        setSheet()
        val opened = top
        drag(by = -280f, millis = 900)
        drag(by = 260f, millis = 1500)
        assertEquals(opened, top, 1f)
        assertEquals(0, dismissed)
    }

    @Test
    fun aShortListKeepsItsOwnHeight() {
        setSheet(rows = 3)
        val opened = top
        assertTrue("no taller than it needs, but its top was at $opened", opened > 600f)
        drag(by = -120f, millis = 900)
        assertEquals(opened, top, 1f)
    }

    @Test
    fun aSheetOpensFullyUnlessAskedNotTo() {
        setSheet(opensPartway = false)
        assertTrue("its top was at $top", top < 160f)
    }

    private fun back(progress: Float) = BackEventCompat(touchX = 0f, touchY = 500f, progress = progress, swipeEdge = BackEventCompat.EDGE_LEFT)

    @Test
    fun theSheetFollowsABackSwipeAndReturnsWhenItIsCancelled() {
        setSheet()
        val opened = top
        val dispatcher = rule.activity.onBackPressedDispatcher
        rule.runOnUiThread {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.5f))
        }
        rule.waitForIdle()
        assertTrue("moved down with the finger", top > opened + 20f)
        rule.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        rule.waitForIdle()
        assertEquals(opened, top, 1f)
        assertEquals(0, dismissed)
    }

    @Test
    fun withAnimationsOffTheSheetStaysPutUntilTheSwipeIsLetGo() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        val previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            setSheet()
            val opened = top
            val dispatcher = rule.activity.onBackPressedDispatcher
            rule.runOnUiThread {
                dispatcher.dispatchOnBackStarted(back(0f))
                dispatcher.dispatchOnBackProgressed(back(0.5f))
            }
            rule.waitForIdle()
            assertEquals(opened, top, 0f)
            rule.runOnUiThread { dispatcher.onBackPressed() }
            rule.waitForIdle()
            assertEquals(1, dismissed)
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
        }
    }

    @Test
    fun aCompletedBackSwipeClosesTheSheet() {
        setSheet()
        val dispatcher = rule.activity.onBackPressedDispatcher
        rule.runOnUiThread {
            dispatcher.dispatchOnBackStarted(back(0f))
            dispatcher.dispatchOnBackProgressed(back(0.8f))
            dispatcher.onBackPressed()
        }
        rule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun buttonsShareTheRowAndStackWhenALabelIsTooLong() {
        rule.setContent {
            NLauncherTheme(ThemeSpec(), surface = V2Surface.Page) {
                Box(Modifier.width(300.dp)) {
                    Column {
                        V2ButtonRow {
                            V2ActionButton("Cancel", onClick = {}, modifier = Modifier.testTag("cancel"))
                            V2ActionButton("Save", onClick = {}, modifier = Modifier.testTag("save"))
                        }
                        V2ButtonRow {
                            V2ActionButton("Keep", onClick = {}, modifier = Modifier.testTag("keep"))
                            V2ActionButton("Uninstall every update", onClick = {}, modifier = Modifier.testTag("long"))
                        }
                    }
                }
            }
        }
        val cancel = rule.onNodeWithTag("cancel").bounds()
        val save = rule.onNodeWithTag("save").bounds()
        assertEquals(cancel.width, save.width, 1f)
        assertEquals(300f, save.right, 1f)
        val keep = rule.onNodeWithTag("keep").bounds()
        val long = rule.onNodeWithTag("long").bounds()
        assertTrue("the main button goes on top", long.bottom <= keep.top + 0.5f)
        assertEquals("stacked buttons keep the row gap", V2Spacing.stackGap.value, keep.top - long.bottom, 1f)
        assertEquals(300f, long.width, 1f)
    }
}
