package com.vijayabaskar.nlauncher.ui.settings

import android.graphics.Color
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsRowsTest {
    @get:Rule
    val rule = createComposeRule()

    private val accent = 0xFF0A66D8.toInt()
    private val paper = CustomPalette(
        id = "custom:paper",
        name = "Paper",
        isDark = false,
        colors = BuiltInPalettes.Light.colors.copy(accent = accent),
    )

    private fun setAppearancePage(settings: LauncherSettings = LauncherSettings(theme = ThemeSettings(mode = ThemeMode.Light))) = rule.setContent {
        NLauncherTheme(settings.theme, surface = V2Surface.Page) {
            SettingsAppearancePage(
                settings = settings,
                iconPacks = emptyList(),
                // The store has not answered yet: what a drag leaves on screen is all the user sees.
                onThemeChange = {},
                onIconsChange = {},
                onDuplicatePalette = { _, _ -> },
                onOpenPalette = {},
                onImportPalette = {},
                onBack = {},
            )
        }
    }

    private fun slider(name: String) =
        rule.onNode(hasContentDescription(name, substring = true) and SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))

    private fun spokenValue(name: String): String? =
        slider(name).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun drag(name: String, fraction: Float) {
        slider(name).performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> setProgress(fraction) }
        rule.waitForIdle()
    }

    @Test
    fun everyAppearanceSliderKeepsItsNewValueWhileTheSaveIsRunning() {
        setAppearancePage()

        for (name in listOf("Corner radius", "Text size", "Opacity", "Wallpaper blur", "Dim wallpaper", "Icon padding")) {
            val before = spokenValue(name)
            drag(name, if (name == "Opacity" || name == "Corner radius") 0.2f else 0.9f)
            assertNotEquals("$name went back to its old value", before, spokenValue(name))
        }
    }

    @Test
    fun aLetGoSliderRestsOnTheStepItSaves() {
        val home = HomeSettings(tiles = emptyList())
        val saved = mutableStateOf(home)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                // Drawn from the unsaved settings, as while the write is running.
                SettingsHomeScreenPage(home = home, theme = ThemeSettings(mode = ThemeMode.Light), onHomeChange = { transform -> saved.value = transform(saved.value) }, onBack = {})
            }
        }

        // 80 + 0.83 * 40 is 113.2, between two steps of 5.
        drag("Icon size", 0.83f)

        assertEquals(115, saved.value.layout.iconScalePercent)
        assertEquals("115 percent", spokenValue("Icon size"))
    }

    @Test
    fun aCustomPalettesRowShowsAllThreeOfItsDotsWhole() {
        setAppearancePage(LauncherSettings(theme = ThemeSettings(mode = ThemeMode.Light, customPalettes = listOf(paper))))

        val row = rule.onNodeWithText("For light appearance").performScrollTo().captureToImage().asAndroidBitmap()

        // Bluish, not equal: the dot's round edge is blended with the card. Nothing else in the row is blue.
        val accentColumns = (0 until row.width).filter { x ->
            (0 until row.height).any { y -> row.getPixel(x, y).let { pixel -> Color.blue(pixel) - Color.red(pixel) > 40 } }
        }
        assertEquals("the accent dot is as wide as the others", 6, accentColumns.size)
    }
}
