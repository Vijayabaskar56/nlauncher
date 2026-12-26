package com.vijayabaskar.nlauncher.ui.settings

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.SavedResult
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

private const val ABOUT = "What is this?"
private const val COPY_LINK = "Copy link"

/** The menu a held settings row opens, over one row of each kind. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsRowMenuTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val calls = mutableListOf<String>()
    private val felt = mutableListOf<HapticFeedbackType>()
    private val favourites = mutableStateListOf<String>()
    private val saved = mutableListOf<SavedResult>()

    private fun setRows(link: String? = null) {
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                felt += hapticFeedbackType
            }
        }
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    val messages = remember { SettingsMessages() }
                    SettingsRowMenuHost(
                        messages = messages,
                        favourites = favourites,
                        onFavouriteChange = { key, result, isFavourite ->
                            saved += result
                            if (isFavourite) favourites += key else favourites -= key
                        },
                    ) {
                        SettingsMessageHost(messages = messages) {
                            Column { SettingsCard(link = link) { Rows() } }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Rows() {
        NavigationRow(label = "Font", about = RowAbout.Font, onClick = { calls += "open" })
        SwitchRow(label = "Hide status bar", about = RowAbout.HideStatusBar, checked = false, onCheckedChange = { calls += "switch" })
        SwitchRow(label = "Weather", about = RowAbout.Weather, checked = false, onCheckedChange = { calls += "weather" }, enabled = false)
        ChoiceRow(
            label = "Units",
            about = RowAbout.WeatherUnits,
            options = listOf("Metric", "Imperial"),
            selected = "Metric",
            optionLabel = { it },
            onSelect = { calls += it },
        )
        SliderRow(
            label = "Icon size",
            about = RowAbout.IconSize,
            value = 100f,
            valueRange = 80f..120f,
            steps = 7,
            valueText = { "${it.toInt()}" },
            spokenValue = { "${it.toInt()} percent" },
            onValueChangeFinished = { calls += "slide" },
        )
        SettingsRow(
            title = "Work",
            about = RowAbout.Tag,
            moves = listOf(CustomAccessibilityAction("Move up") { calls += "up"; true }),
            action = { NamedActionButton(label = "Pause", spokenLabel = "Pause, Work", onClick = { calls += "pause" }) },
        )
    }

    private fun text(about: RowAbout) = context.getString(about.text)

    private fun row(title: String): SemanticsNodeInteraction = rule.onNodeWithText(title)

    private fun hold(title: String) {
        row(title).performTouchInput { longClick() }
        rule.waitForIdle()
    }

    /** The menu speaks its items' names in place of their text. */
    private fun item(name: String): SemanticsNodeInteraction = rule.onNodeWithContentDescription(name)

    private fun pick(name: String) {
        item(name).performClick()
        rule.waitForIdle()
    }

    private fun actionsOf(title: String): List<CustomAccessibilityAction> =
        row(title).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()

    @Test
    fun everyKindOfRowExplainsItselfOnAHoldAndDoesNothingElse() {
        val rows = mapOf(
            "Font" to RowAbout.Font,
            "Hide status bar" to RowAbout.HideStatusBar,
            "Weather" to RowAbout.Weather,
            "Units" to RowAbout.WeatherUnits,
            "Icon size" to RowAbout.IconSize,
            "Work" to RowAbout.Tag,
        )
        setRows()
        for ((title, about) in rows) {
            felt.clear()
            hold(title)
            assertEquals("$title is felt once", 1, felt.size)
            pick(ABOUT)
            rule.onNodeWithText(text(about)).assertIsDisplayed()
            rule.runOnUiThread { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
            rule.waitForIdle()
            rule.onNodeWithText(text(about)).assertDoesNotExist()
        }
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun aHoldOnAChoiceOpensTheMenuAndATapStillChooses() {
        setRows()
        hold("Imperial")
        item(ABOUT).assertIsDisplayed()
        assertEquals("letting go chooses nothing", emptyList<String>(), calls)
        pick(ABOUT)
        rule.onNodeWithText(text(RowAbout.WeatherUnits)).assertIsDisplayed()
    }

    @Test
    fun tapsStillDoWhatTheyDid() {
        setRows()
        for (title in listOf("Font", "Hide status bar", "Imperial")) row(title).performClick()
        rule.onNodeWithContentDescription("Pause, Work").performClick()

        assertEquals(listOf("open", "switch", "Imperial", "pause"), calls)
        item(ABOUT).assertDoesNotExist()
    }

    @Test
    fun aHoldOnARowsButtonIsTheButtons() {
        setRows()
        rule.onNodeWithContentDescription("Pause, Work").performTouchInput { longClick() }
        rule.waitForIdle()

        item(ABOUT).assertDoesNotExist()
    }

    @Test
    fun aScreenReaderGetsTheItemsWithoutAHold() {
        setRows(link = "launcher-appearance")
        assertEquals(listOf("Move up", ABOUT, COPY_LINK), actionsOf("Work").map { it.label })
        for (title in listOf("Font", "Units")) assertEquals(title, listOf(ABOUT, COPY_LINK), actionsOf(title).map { it.label })
        assertEquals(listOf(ABOUT, COPY_LINK, "Add to favourites"), actionsOf("Icon size").map { it.label })

        rule.runOnUiThread { actionsOf("Units").first().action() }
        rule.waitForIdle()
        rule.onNodeWithText(text(RowAbout.WeatherUnits)).assertIsDisplayed()
    }

    @Test
    fun copyLinkCopiesTheRowsOwnPageElseTheOneItIsOn() {
        setRows(link = "launcher-appearance")
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        for ((title, link) in listOf("Icon size" to "home-icon-size", "Font" to "appearance")) {
            hold(title)
            pick(COPY_LINK)
            assertEquals("nlauncher://settings/$link", clipboard.primaryClip?.getItemAt(0)?.text)
            rule.onNodeWithText("Link copied").assertIsDisplayed()
        }
    }

    @Test
    fun aPageSearchCannotOpenOffersNoLink() {
        setRows(link = null)
        hold("Font")

        item(ABOUT).assertIsDisplayed()
        item(COPY_LINK).assertDoesNotExist()
    }

    @Test
    fun aRowSearchFindsCanBeStarredAndUnstarred() {
        setRows()
        hold("Icon size")
        pick("Add to favourites")
        assertEquals(listOf(ResultKey(ResultKind.Setting, "setting:launcher-home-icon-size").serialized), favourites.toList())
        assertTrue("saved under its search name", saved.single().title.isNotBlank())

        hold("Icon size")
        pick("Remove from favourites")
        assertEquals(emptyList<String>(), favourites.toList())

        hold("Font")
        item(ABOUT).assertIsDisplayed()
        item("Add to favourites").assertDoesNotExist()
    }
}
