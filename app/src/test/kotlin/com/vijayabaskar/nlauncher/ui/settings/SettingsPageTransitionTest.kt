package com.vijayabaskar.nlauncher.ui.settings

import android.content.ContentResolver
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsPageTransitionTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f

    private val paper = CustomPalette(
        id = "custom:paper",
        name = "Paper",
        isDark = false,
        colors = BuiltInPalettes.Light.colors.copy(accent = 0xFF0A66D8.toInt()),
    )

    @Before
    fun enableAnimations() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreAnimations() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
    }

    private fun setSettingsScreen(initialSection: LauncherSettingsSection? = LauncherSettingsSection.Appearance) {
        val settings = mutableStateOf(
            LauncherSettings(
                theme = ThemeSettings(
                    mode = ThemeMode.Light,
                    lightPaletteId = paper.id,
                    customPalettes = listOf(paper),
                ),
            ),
        )
        rule.setContent {
            NLauncherTheme(settings.value.theme, surface = V2Surface.Page) {
                SettingsScreen(
                    settings = settings.value,
                    iconPacks = emptyList(),
                    onSettingsChange = { transform -> settings.value = transform(settings.value) },
                    onBack = {},
                    initialSection = initialSection,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun openPaletteEditor() {
        rule.onNodeWithText("For light appearance").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Copy as JSON").assertExists()
    }

    @Test
    fun colourEditorKeepsItsContentWhileSlidingOutOnBack() {
        setSettingsScreen()
        openPaletteEditor()

        rule.onNodeWithContentDescription("Edit Accent", substring = true).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Saturation and brightness").assertExists()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Back").performClick()
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithContentDescription("Saturation and brightness").assertExists()
    }

    @Test
    fun paletteEditorKeepsItsContentWhileSlidingOutOnBack() {
        setSettingsScreen()
        openPaletteEditor()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Back").performClick()
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithText("Copy as JSON").assertExists()
    }

    @Test
    fun paletteEditorKeepsItsContentWhileSlidingOutAfterDelete() {
        setSettingsScreen()
        openPaletteEditor()

        rule.onNodeWithText("Delete palette").performScrollTo().performClick()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Delete").performClick()
        // The dialog leaves first; the palette goes, and the page with it, once it has.
        rule.mainClock.advanceTimeUntil { rule.onAllNodesWithText("Delete Paper?").fetchSemanticsNodes().isEmpty() }
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithText("Copy as JSON").assertExists()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Copy as JSON").assertDoesNotExist()
    }

    private fun topOf(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    /** The system Back, for a page scrolled down past its own back arrow. */
    private fun pressBack() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    @Config(qualifiers = "w412dp-h500dp-mdpi")
    fun backReturnsToTheSamePlaceOnThePage() {
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Backup").performScrollTo()
        val before = topOf("Backup")

        rule.onNodeWithText("Backup").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Gestures").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()

        assertEquals(before.value, topOf("Backup").value, 0.5f)
    }

    @Test
    fun aPageOpenedAgainStartsAtItsTop() {
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()
        val top = topOf("Shape")
        rule.onNodeWithText("Icon pack").performScrollTo()

        pressBack()
        rule.waitForIdle()
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()

        assertEquals(top.value, topOf("Shape").value, 0.5f)
    }

    @Test
    fun theRowsOfAnArrivingPageDoNotMoveInsideIt() {
        setSettingsScreen(initialSection = null)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Appearance").performClick()
        rule.mainClock.advanceTimeBy(48)
        val labelMidway = topOf("Shape")
        val rowMidway = topOf("Corner radius")
        rule.mainClock.advanceTimeBy(2_000)

        assertTrue("the page itself is still on its way", labelMidway > topOf("Shape"))
        assertEquals((topOf("Corner radius") - topOf("Shape")).value, (rowMidway - labelMidway).value, 0.5f)
    }

    @Test
    fun aPageTurnedBackMidwayLeavesFromWhereItIs() {
        setSettingsScreen(initialSection = null)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Appearance").performClick()
        rule.mainClock.advanceTimeBy(64)
        val interruptedAt = topOf("Shape")

        pressBack()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }

        assertEquals("no jump when turned back", interruptedAt.value, topOf("Shape").value, 10f)
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Shape").assertDoesNotExist()
        rule.onNodeWithText("Gestures").assertExists()
    }

    @Test
    fun withAnimationsOffAPageIsThereAtOnce() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        setSettingsScreen(initialSection = null)
        rule.mainClock.autoAdvance = false

        rule.onNodeWithText("Appearance").performClick()
        // Delivers the click with the clock stopped: with no motion, nothing else schedules a frame here.
        rule.waitForIdle()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val first = topOf("Shape")
        rule.onNodeWithText("Gestures").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(1_000)

        assertEquals(topOf("Shape").value, first.value, 0f)
    }

    // The tag manager over Settings

    /** Sets [value] where composition will see it: a write from the test thread is only noticed on the next idle. */
    private fun MutableState<Boolean>.set(value: Boolean) {
        rule.runOnUiThread { this.value = value }
        rule.waitForIdle()
    }

    private fun setOverlay(): MutableState<Boolean> {
        val visible = mutableStateOf(false)
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                BasicText("Beneath")
                SettingsOverlayPage(visible = visible.value) { BasicText("Over") }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        return visible
    }

    @Test
    fun anOverlayPageSlidesInAndTurnsBackFromWhereItIs() {
        val visible = setOverlay()
        visible.set(true)
        rule.mainClock.advanceTimeBy(64)
        val midway = topOf("Over").value
        assertTrue("below its place, within the slide: $midway", midway > 0f && midway < 28f)

        visible.set(false)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("no jump when turned back", midway, topOf("Over").value, 10f)

        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Over").assertDoesNotExist()
        rule.onNodeWithText("Beneath").assertExists()
    }

    @Test
    fun withAnimationsOffAnOverlayPageComesAndGoesAtOnce() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val visible = setOverlay()

        visible.set(true)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(0f, topOf("Over").value, 0f)

        visible.set(false)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("Over").assertDoesNotExist()
    }
}
