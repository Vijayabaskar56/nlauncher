package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With a keyboard, whatever is open over a page keeps the focus: nothing under it can be reached or pressed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class V2FocusTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var focus: FocusManager
    private lateinit var inputMode: InputModeManager

    private fun show(overlay: @Composable () -> Unit) {
        rule.setContent {
            NLauncherTheme(ThemeSpec(), surface = V2Surface.Page) {
                focus = LocalFocusManager.current
                inputMode = LocalInputModeManager.current
                Box(Modifier.fillMaxSize()) {
                    Column {
                        V2ActionButton(label = "Page one", onClick = {})
                        V2ActionButton(label = "Page two", onClick = {})
                    }
                    overlay()
                }
            }
        }
        rule.runOnUiThread { inputMode.requestInputMode(InputMode.Keyboard) }
        rule.waitForIdle()
    }

    private fun move(direction: FocusDirection, times: Int = 1) {
        repeat(times) {
            rule.runOnUiThread { focus.moveFocus(direction) }
            rule.waitForIdle()
        }
    }

    private fun assertFocusStaysOn(vararg labels: String) {
        for (direction in listOf(FocusDirection.Next, FocusDirection.Previous, FocusDirection.Up, FocusDirection.Down)) {
            move(direction, times = labels.size + 2)
            rule.onNodeWithText("Page one").assertIsNotFocused()
            rule.onNodeWithText("Page two").assertIsNotFocused()
        }
        move(FocusDirection.Next, times = labels.size + 2)
        rule.onNode(hasText(labels.last()) or hasContentDescription(labels.last())).assertIsFocused()
    }

    @Composable
    private fun Buttons() {
        V2ActionButton(label = "Keep", onClick = {})
        V2ActionButton(label = "Remove", onClick = {})
    }

    @Test
    fun aSheetKeepsTheFocus() {
        show { V2BottomSheet(onDismiss = {}) { Buttons() } }
        assertFocusStaysOn("Keep", "Remove")
    }

    @Test
    fun aDialogKeepsTheFocus() {
        show { V2Dialog(onDismiss = {}) { Buttons() } }
        assertFocusStaysOn("Keep", "Remove")
    }

    @Test
    fun theOverflowMenuTakesTheFocusAndKeepsIt() {
        var open by mutableStateOf(false)
        val actions = listOf("Sort", "Settings").map { label -> V2OverflowAction(label = label, glyph = V2Glyphs.Plus, onClick = {}) }
        show { V2OverflowMenuOverlay(open = open, anchor = Rect(200f, 200f, 248f, 248f), actions = actions, onDismiss = {}) }
        move(FocusDirection.Next)
        rule.onNodeWithText("Page one").assertIsFocused()

        open = true
        rule.waitForIdle()

        rule.onNodeWithText("Page one").assertIsNotFocused()
        assertFocusStaysOn("Sort", "Settings")
    }

    @Test
    fun aMenuOpenedByAFingerTakesTheFocusOnceAKeyIsPressed() {
        val touched = object : InputModeManager {
            override var inputMode by mutableStateOf(InputMode.Touch)
            override fun requestInputMode(inputMode: InputMode) = true
        }
        var open by mutableStateOf(false)
        val actions = listOf("Sort", "Settings").map { label -> V2OverflowAction(label = label, glyph = V2Glyphs.Plus, onClick = {}) }
        val field = FocusRequester()
        show {
            CompositionLocalProvider(LocalInputModeManager provides touched) {
                Box(Modifier.testTag("field").focusRequester(field).focusable())
                V2OverflowMenuOverlay(open = open, anchor = Rect(200f, 200f, 248f, 248f), actions = actions, onDismiss = {})
            }
        }
        rule.runOnUiThread { field.requestFocus() }
        open = true
        rule.waitForIdle()
        rule.onNodeWithTag("field").assertIsFocused()

        touched.inputMode = InputMode.Keyboard
        rule.waitForIdle()

        rule.onNodeWithTag("field").assertIsNotFocused()
        assertFocusStaysOn("Sort", "Settings")
    }
}
