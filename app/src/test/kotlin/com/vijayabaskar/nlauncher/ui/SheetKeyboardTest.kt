package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** When the keyboard comes back to Search after an item sheet, and when it stays down. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SheetKeyboardTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calculator = InstalledApp(
        component = ComponentName("com.example.calculator", ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = "Calculator",
    )
    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    @Test
    fun holdsSearchBackOnlyWhileASheetThatFoundTheKeyboardUpIsOpen() {
        val sheetKeyboard = SheetKeyboard { true }
        assertFalse(sheetKeyboard.holdsBack(isSheetOpen = false))
        sheetKeyboard.onSheetOpening()
        assertTrue(sheetKeyboard.holdsBack(isSheetOpen = true))
        // Closing turns Search ready again, which is what raises the keyboard.
        assertFalse(sheetKeyboard.holdsBack(isSheetOpen = false))
    }

    @Test
    fun neverTurnsSearchReadyWhenTheKeyboardWasDown() {
        val sheetKeyboard = SheetKeyboard { false }
        sheetKeyboard.onSheetOpening()
        assertFalse(sheetKeyboard.holdsBack(isSheetOpen = true))
        sheetKeyboard.onLeavingSearch()
        assertFalse(sheetKeyboard.holdsBack(isSheetOpen = false))
    }

    @Test
    fun staysDownWhileAnActionLeavesSearch_andReturnsAfterIt() {
        val sheetKeyboard = SheetKeyboard { true }
        sheetKeyboard.onSheetOpening()
        sheetKeyboard.onLeavingSearch()
        assertTrue(sheetKeyboard.holdsBack(isSheetOpen = false))
        sheetKeyboard.onArrived()
        assertFalse(sheetKeyboard.holdsBack(isSheetOpen = false))
    }

    @Test
    fun doesNotRaiseTheKeyboardUnderASheetOpenedAfterALaunchThatFailed() {
        var isUp = true
        val sheetKeyboard = SheetKeyboard { isUp }
        sheetKeyboard.onSheetOpening()
        sheetKeyboard.onLeavingSearch()
        isUp = false
        sheetKeyboard.onSheetOpening()
        assertTrue(sheetKeyboard.holdsBack(isSheetOpen = true))
    }

    /** The launcher's own settings pages open inside the activity, so no resume says they closed. */
    @Test
    fun staysDownUnderTheLaunchersOwnSettings_andReturnsAsTheyClose() {
        var isSettingsOpen by mutableStateOf(false)
        val sheetKeyboard = SheetKeyboard { true }
        rule.setContent { SheetKeyboardArrivals(sheetKeyboard, isSearchReady = { true }, isCovered = { isSettingsOpen }) }
        rule.runOnIdle {
            sheetKeyboard.onSheetOpening()
            sheetKeyboard.onLeavingSearch()
            isSettingsOpen = true
        }
        rule.runOnIdle { assertTrue(sheetKeyboard.holdsBack(isSheetOpen = false)) }
        isSettingsOpen = false
        rule.runOnIdle { assertFalse(sheetKeyboard.holdsBack(isSheetOpen = false)) }
    }

    @Test
    fun theSearchFieldTakesTheFocusBackAfterTheSheet_ifItHadTheKeyboard() {
        showSearchWithPanel(SheetKeyboard { true })
        searchField().assertIsFocused()
        longPressCalculator()
        searchField().assertIsNotFocused()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithText("App info").assertDoesNotExist()
        searchField().assertIsFocused()
    }

    @Test
    fun theSearchFieldTakesTheFocusBackAfterAnActionThatStaysInSearch() {
        showSearchWithPanel(SheetKeyboard { true })
        longPressCalculator()
        rule.onNodeWithText("Hide").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("App info").assertDoesNotExist()
        searchField().assertIsFocused()
    }

    /** The sheet is dismissed before the action runs, so the hold must pass from one to the other unseen. */
    @Test
    fun theSearchFieldStaysOutOfFocusAfterAnActionThatLeavesSearch() {
        val sheetKeyboard = SheetKeyboard { true }
        showSearchWithPanel(sheetKeyboard, onAppInfo = sheetKeyboard::onLeavingSearch)
        longPressCalculator()
        rule.onNodeWithText("App info").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Hide").assertDoesNotExist()
        searchField().assertIsNotFocused()
    }

    @Test
    fun theSearchFieldStaysOutOfFocusAfterTheSheet_ifTheKeyboardWasDown() {
        showSearchWithPanel(SheetKeyboard { false })
        longPressCalculator()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithText("App info").assertDoesNotExist()
        searchField().assertIsNotFocused()
    }

    @Test
    fun theFieldTakesTheFocusBackEvenWhenSearchOpensWithoutTheKeyboard() {
        showSearchWithPanel(SheetKeyboard { true }, opensKeyboard = false)
        searchField().assertIsNotFocused()
        searchField().performClick()
        searchField().assertIsFocused()
        longPressCalculator()
        searchField().assertIsNotFocused()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        searchField().assertIsFocused()
    }

    /** Search and the sheet wired as the activity wires them. */
    private fun showSearchWithPanel(sheetKeyboard: SheetKeyboard, opensKeyboard: Boolean = true, onAppInfo: () -> Unit = {}) {
        var target by mutableStateOf<LauncherResult?>(null)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = "",
                    sections = listOf(ResultSection(ResultSectionKind.Applications, listOf(AppResult(calculator)))),
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
                    icons = icons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = { result ->
                        sheetKeyboard.onSheetOpening()
                        target = result
                    },
                    onClose = {},
                    opensKeyboard = opensKeyboard,
                    keyboardHeld = sheetKeyboard.holdsBack(isSheetOpen = target != null),
                )
                target?.let { result ->
                    ResultActionPanel(
                        result = result,
                        isFavorite = false,
                        isHidden = false,
                        isOnHome = false,
                        tags = emptyList(),
                        icons = icons,
                        iconStyleKey = 0,
                        onOpen = {},
                        onSetFavorite = { _, _ -> },
                        onAddToHome = {},
                        onSaveTags = { _, _ -> },
                        onCustomize = {},
                        onSetHidden = { _, _ -> },
                        onAppInfo = { onAppInfo() },
                        onUninstall = {},
                        onDismiss = { target = null },
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun searchField() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HintText))

    private fun longPressCalculator() {
        rule.onNodeWithText("Calculator").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText("App info").assertExists()
    }
}
