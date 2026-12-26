package com.vijayabaskar.nlauncher.ui.settings

import android.content.ContentResolver
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** The parts every settings page is built from: how dialogs and sheets answer, messages and dependent rows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsSharedPartsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f
    private val calls = mutableListOf<String>()

    @Before
    fun enableAnimations() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        setAnimatorScale(1f)
    }

    @After
    fun restoreAnimations() = setAnimatorScale(previousScale)

    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()

    // Confirm dialog

    private fun setConfirm() {
        val open = mutableStateOf(true)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                BackHandler { calls += "page back" }
                if (open.value) {
                    ConfirmDialog(
                        title = "Replace?",
                        message = "Everything goes.",
                        confirmLabel = "Replace",
                        onConfirm = {
                            calls += "confirm"
                            open.value = false
                        },
                        onDismiss = {
                            calls += "dismiss"
                            open.value = false
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    /** A caller that forgets what is pending when dismissed, as the backup does, must not be dismissed first. */
    @Test
    fun aConfirmRunsOnTheTapAndIsNotADismissal() {
        setConfirm()
        rule.mainClock.autoAdvance = false
        tap("Replace")
        assertEquals("before another frame", listOf("confirm"), calls)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf("confirm"), calls)
        rule.onNodeWithText("Replace?").assertDoesNotExist()
    }

    @Test
    fun cancelRunsOnlyTheDismiss() {
        setConfirm()
        tap("Cancel")
        rule.waitForIdle()

        assertEquals(listOf("dismiss"), calls)
        rule.onNodeWithText("Replace?").assertDoesNotExist()
    }

    /** The dialog is a window of its own, so the page behind it hears Back only if it is passed on. */
    private fun pressBackInTheDialog() {
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        rule.runOnUiThread { dialog.onBackPressedDispatcher.onBackPressed() }
    }

    @Test
    fun backWhileTheDialogLeavesGoesToThePageBehind() {
        setConfirm()
        rule.mainClock.autoAdvance = false
        tap("Cancel")
        rule.mainClock.advanceTimeBy(48)
        pressBackInTheDialog()
        assertEquals(listOf("page back"), calls)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf("page back", "dismiss"), calls)
    }

    /** The window covers the page, so it would hold every touch until the dialog in it has left. */
    @Test
    fun theDialogsWindowLetsTouchesThroughOnlyWhileItLeaves() {
        setConfirm()
        assertFalse("open", dialogWindowIsUntouchable())

        rule.mainClock.autoAdvance = false
        tap("Cancel")
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("still leaving", emptyList<String>(), calls)
        assertTrue("leaving", dialogWindowIsUntouchable())
    }

    private fun dialogWindowIsUntouchable(): Boolean {
        val flags = ShadowDialog.getLatestDialog().window!!.attributes.flags
        return flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0
    }

    /** The system's own fade would keep an answered dialog on screen after it has closed. */
    @Test
    fun theDialogsWindowHasNoAnimationOfItsOwn() {
        setConfirm()
        assertEquals(0, ShadowDialog.getLatestDialog().window!!.attributes.windowAnimations)
    }

    @Test
    fun backOnAnOpenDialogOnlyDismissesIt() {
        setConfirm()
        pressBackInTheDialog()
        rule.waitForIdle()
        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun aSecondTapBeforeTheDialogIsGoneDoesNothing() {
        setConfirm()
        rule.mainClock.autoAdvance = false
        tap("Replace")
        tap("Replace")
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(listOf("confirm"), calls)
    }

    @Test
    fun aConfirmTappedAfterCancelDoesNotRun() {
        setConfirm()
        rule.mainClock.autoAdvance = false
        tap("Cancel")
        rule.mainClock.advanceTimeBy(32)
        tap("Replace")
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(listOf("dismiss"), calls)
        rule.onNodeWithText("Replace?").assertDoesNotExist()
    }

    @Test
    fun withAnimationsOffAConfirmStillRunsOnlyTheConfirm() {
        setAnimatorScale(0f)
        setConfirm()
        tap("Replace")
        rule.waitForIdle()

        assertEquals(listOf("confirm"), calls)
    }

    // Picker sheet

    @Test
    fun aPickHidesTheSheetAndRunsOnTheTap() {
        val open = mutableStateOf(true)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                if (open.value) {
                    SettingsPickerSheet(
                        title = "Icon shape",
                        choices = listOf("Circle", "Square").map { shape ->
                            SettingsChoice(title = shape, selected = shape == "Circle", onPick = { calls += shape })
                        },
                        onDismiss = {
                            calls += "dismiss"
                            open.value = false
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tap("Square")
        assertEquals("before another frame", listOf("dismiss", "Square"), calls)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf("dismiss", "Square"), calls)
        rule.onNodeWithText("Icon shape").assertDoesNotExist()
    }

    // Messages

    private fun setMessages(): SettingsMessages {
        val messages = SettingsMessages()
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                SettingsMessageHost(messages = messages, modifier = Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize()) }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        return messages
    }

    private fun SettingsMessages.post(text: String, actionLabel: String? = null) {
        rule.runOnUiThread { show(text, actionLabel = actionLabel, onExpired = { calls += "expired" }, onAction = { calls += "action" }) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun aMessageLeavesByItselfAfterItsTime() {
        val messages = setMessages()
        messages.post("Saved")
        rule.mainClock.advanceTimeBy(V2MessageWindowMs - 500)
        rule.onNodeWithText("Saved").assertExists()

        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Saved").assertDoesNotExist()
    }

    @Test
    fun theSameMessagePostedAgainGetsItsFullTime() {
        val messages = setMessages()
        messages.post("Saved")
        rule.mainClock.advanceTimeBy(V2MessageWindowMs - 500)
        messages.post("Saved")
        rule.mainClock.advanceTimeBy(V2MessageWindowMs - 500)

        rule.onNodeWithText("Saved").assertExists()
    }

    @Test
    fun aMessagesButtonRunsItOnceAndClosesThePill() {
        val messages = setMessages()
        messages.post("Removed Chrome", actionLabel = "Undo")
        rule.mainClock.advanceTimeBy(300)
        tap("Undo")
        rule.mainClock.advanceTimeBy(500)

        assertEquals(listOf("action"), calls)
        rule.onNodeWithText("Removed Chrome").assertDoesNotExist()
    }

    @Test
    fun aMessageNobodyActedOnExpiresOnce() {
        val messages = setMessages()
        messages.post("Removed Chrome", actionLabel = "Undo")
        rule.mainClock.advanceTimeBy(V2MessageWindowMs + 500)
        assertEquals(listOf("expired"), calls)

        messages.post("Removed Maps", actionLabel = "Undo")
        messages.post("Removed Clock", actionLabel = "Undo")
        assertEquals("a newer message takes the last one's button away", listOf("expired", "expired"), calls)
    }

    @Test
    fun aMessageExpiresWhenItsPageLeaves() {
        val messages = SettingsMessages()
        val isOpen = mutableStateOf(true)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                if (isOpen.value) SettingsMessageHost(messages = messages) { Box(Modifier.fillMaxSize()) }
            }
        }
        rule.mainClock.autoAdvance = false
        messages.post("Removed Chrome", actionLabel = "Undo")
        rule.runOnUiThread { isOpen.value = false }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()

        assertEquals(listOf("expired"), calls)
    }

    @Test
    fun aPageWithNoHostPostsNowhere() {
        rule.setContent {
            val messages = LocalSettingsMessages.current
            messages.show("Lost")
            BasicText(if (messages.current == null) "nothing held" else "held")
        }
        rule.onNodeWithText("nothing held").assertExists()
    }

    // Dependent rows

    private val shown = mutableStateOf(false)

    private fun setDependentRows() {
        rule.setContent {
            Column {
                DependentRows(visible = shown.value) {
                    BasicText("Clock face\nand\nmore", Modifier.clickable { calls += "row" })
                }
                BasicText("Next")
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun setShown(value: Boolean) {
        rule.runOnUiThread { shown.value = value }
        rule.waitForIdle()
    }

    private fun nextTop() = rule.onNodeWithText("Next").getUnclippedBoundsInRoot().top.value

    @Test
    fun dependentRowsOpenInPlaceAndTurnBackFromWhereTheyAre() {
        setDependentRows()
        setShown(true)
        rule.mainClock.advanceTimeBy(64)
        val before = nextTop()
        rule.mainClock.advanceTimeByFrame()
        val midway = nextTop()
        assertTrue("on its way open: $before, $midway", midway > before && before > 0f)

        setShown(false)
        rule.mainClock.advanceTimeByFrame()
        // The spring keeps its speed as it turns, so the next frame may go on, but no further than the last.
        assertEquals("no jump when turned back", midway, nextTop(), midway - before)

        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(0f, nextTop(), 0f)
    }

    private fun tapTopLeft() = rule.onRoot().performTouchInput { click(Offset(4f, 4f)) }

    @Test
    fun aDependentRowTakesATapWhileItOpensAndNoneWhileItCloses() {
        setDependentRows()
        setShown(true)
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        tapTopLeft()
        assertEquals("opening", listOf("row"), calls)

        rule.mainClock.advanceTimeBy(2_000)
        setShown(false)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("still closing", nextTop() > 8f)
        tapTopLeft()
        assertEquals("closing", listOf("row"), calls)
    }

    @Test
    fun withAnimationsOffDependentRowsAreThereAtOnce() {
        setAnimatorScale(0f)
        setDependentRows()
        setShown(true)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val open = nextTop()
        rule.mainClock.advanceTimeBy(1_000)

        assertTrue(open > 0f)
        assertEquals(nextTop(), open, 0f)
    }

    // Disabled rows

    @Test
    fun aDisabledRowTakesNoTapsAndKeepsItsReason() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                Column {
                    SwitchRow(label = "Weather", about = RowAbout.Weather, checked = false, onCheckedChange = { calls += "switch" }, description = "Turn on online results", enabled = false)
                    NavigationRow(label = "City", about = RowAbout.WeatherCity, onClick = { calls += "open" }, enabled = false)
                    SettingsNote("Only a note")
                }
            }
        }
        for (text in listOf("Weather", "City")) {
            rule.onNodeWithText(text).assertIsNotEnabled().performClick()
        }
        rule.waitForIdle()

        assertEquals(emptyList<String>(), calls)
        rule.onNodeWithText("Turn on online results", substring = true).assertExists()
        rule.onNodeWithText("Only a note").assertHasNoClickAction()
    }

    @Test
    fun aWaitingRowStillTakesTheChoice() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                Column {
                    SwitchRow(label = "Weather", about = RowAbout.Weather, checked = false, onCheckedChange = { calls += "switch" }, waiting = true)
                    NavigationRow(label = "City", about = RowAbout.WeatherCity, onClick = { calls += "open" }, waiting = true)
                    ChoiceRow(
                        label = "Units",
                        about = RowAbout.WeatherUnits,
                        options = listOf("Metric", "Imperial"),
                        selected = "Metric",
                        optionLabel = { it },
                        onSelect = { calls += it },
                        waiting = true,
                    )
                }
            }
        }
        for (text in listOf("Weather", "City", "Imperial")) rule.onNodeWithText(text).performClick()
        rule.waitForIdle()

        assertEquals(listOf("switch", "open", "Imperial"), calls)
    }
}
