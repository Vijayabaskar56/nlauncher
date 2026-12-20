package com.vijayabaskar.nlauncher.ui.settings

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.After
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
    val rule = createComposeRule()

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

    private fun setSettingsScreen() {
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
                    initialSection = LauncherSettingsSection.Appearance,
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
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithText("Copy as JSON").assertExists()
    }
}
